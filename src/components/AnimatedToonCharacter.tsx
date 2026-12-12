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
  {id: 'felix', name: 'Felix', role: 'Clubhouse Cat', expressionStyle: 'Smug wink & startled whiskers'},
  {id: 'byte', name: 'Byte', role: 'Tactical Bot', expressionStyle: 'LED visor ^ ^, ••• & !?!'},
  {id: 'squawk', name: 'Capt. Squawk', role: 'Trickster Parrot', expressionStyle: 'Tilted pirate hat & squawk'},
  {id: 'hoot', name: 'Prof. Hoot', role: 'Grandmaster Owl', expressionStyle: 'Wise brow & crooked specs'},
];

export const PLAYER_TOON_ASSETS: Record<ToonMood, string> = {
  idle: '/src/assets/images/player_sprite_idle_1795887551673.jpg',
  happy: '/src/assets/images/player_sprite_happy_1795887552235.jpg',
  think: '/src/assets/images/player_sprite_think_1795887552666.jpg',
  shock: '/src/assets/images/player_sprite_shock_1795887554643.jpg',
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

const cutoutCache = new Map<string, string>();
const inflightCutouts = new Map<string, Promise<string>>();

function isNearWhite(r: number, g: number, b: number): boolean {
  const max = Math.max(r, g, b);
  const min = Math.min(r, g, b);
  return min >= 230 && max - min <= 22;
}

function isPureWhiteHole(r: number, g: number, b: number): boolean {
  const max = Math.max(r, g, b);
  const min = Math.min(r, g, b);
  return min >= 246 && max - min <= 10;
}

async function createTransparentCutout(src: string, mood: ToonMood): Promise<string> {
  const cacheKey = `${mood}:${src}`;
  const existing = cutoutCache.get(cacheKey);
  if (existing) return existing;

  const pending = inflightCutouts.get(cacheKey);
  if (pending) return pending;

  const work = new Promise<string>((resolve, reject) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.referrerPolicy = 'no-referrer';
    img.onload = () => {
      try {
        const size = 440;
        const canvas = document.createElement('canvas');
        canvas.width = size;
        canvas.height = size;
        const ctx = canvas.getContext('2d', {willReadFrequently: true});
        if (!ctx) {
          resolve(src);
          return;
        }
        ctx.drawImage(img, 0, 0, size, size);
        const imageData = ctx.getImageData(0, 0, size, size);
        const data = imageData.data;
        const total = size * size;
        const visited = new Uint8Array(total);
        const queue = new Int32Array(total);
        let head = 0;
        let tail = 0;

        const enqueueIfWhite = (idx: number) => {
          if (visited[idx]) return;
          const p = idx * 4;
          if (isNearWhite(data[p], data[p + 1], data[p + 2])) {
            visited[idx] = 1;
            queue[tail++] = idx;
          }
        };

        // Seed flood-fill along outer image edges
        for (let x = 0; x < size; x++) {
          enqueueIfWhite(x);
          enqueueIfWhite((size - 1) * size + x);
        }
        for (let y = 0; y < size; y++) {
          enqueueIfWhite(y * size);
          enqueueIfWhite(y * size + (size - 1));
        }

        while (head < tail) {
          const idx = queue[head++];
          const p = idx * 4;
          data[p + 3] = 0;

          const x = idx % size;
          const y = (idx - x) / size;
          if (x > 0) enqueueIfWhite(idx - 1);
          if (x < size - 1) enqueueIfWhite(idx + 1);
          if (y > 0) enqueueIfWhite(idx - size);
          if (y < size - 1) enqueueIfWhite(idx + size);
        }

        // Also clear enclosed pure-white arm-crook gaps near lower outer sides (away from cards/shirts)
        if (mood === 'idle' || mood === 'shock' || mood === 'think') {
          const seedArmCrook = (sx: number, sy: number) => {
            const startIdx = sy * size + sx;
            if (visited[startIdx]) return;
            const sp = startIdx * 4;
            if (!isPureWhiteHole(data[sp], data[sp + 1], data[sp + 2])) return;
            let localTail = 0;
            const localQueue: number[] = [startIdx];
            const localSeen = new Set<number>([startIdx]);
            let aborted = false;
            while (localTail < localQueue.length) {
              const cur = localQueue[localTail++];
              const cx = cur % size;
              const cy = (cur - cx) / size;
              if (cy < size * 0.64 || (cx > size * 0.34 && cx < size * 0.66)) {
                aborted = true;
                break;
              }
              const neighbors = [
                cx > 0 ? cur - 1 : -1,
                cx < size - 1 ? cur + 1 : -1,
                cy > 0 ? cur - size : -1,
                cy < size - 1 ? cur + size : -1,
              ];
              for (const n of neighbors) {
                if (n < 0 || visited[n] || localSeen.has(n)) continue;
                const np = n * 4;
                if (isNearWhite(data[np], data[np + 1], data[np + 2])) {
                  localSeen.add(n);
                  localQueue.push(n);
                }
              }
            }
            if (!aborted && localQueue.length < 4500) {
              for (const cur of localQueue) {
                visited[cur] = 1;
                data[cur * 4 + 3] = 0;
              }
            }
          };

          for (let y = Math.floor(size * 0.72); y < Math.floor(size * 0.92); y += 8) {
            seedArmCrook(Math.floor(size * 0.25), y);
            if (mood !== 'think') {
              seedArmCrook(Math.floor(size * 0.75), y);
            }
          }
        }

        // Feather 1px fringe bordering transparent background to eliminate white halo
        for (let y = 1; y < size - 1; y++) {
          for (let x = 1; x < size - 1; x++) {
            const idx = y * size + x;
            const p = idx * 4;
            if (data[p + 3] === 0) continue;
            const touchesCutout =
              data[(idx - 1) * 4 + 3] === 0 ||
              data[(idx + 1) * 4 + 3] === 0 ||
              data[(idx - size) * 4 + 3] === 0 ||
              data[(idx + size) * 4 + 3] === 0;
            if (touchesCutout) {
              const lum = (data[p] + data[p + 1] + data[p + 2]) / 3;
              if (lum > 205) {
                data[p + 3] = Math.max(0, Math.round((255 - lum) * 3.5));
              } else if (lum > 150) {
                data[p + 3] = 185;
              }
            }
          }
        }

        ctx.putImageData(imageData, 0, 0);
        const out = canvas.toDataURL('image/png');
        cutoutCache.set(cacheKey, out);
        resolve(out);
      } catch {
        resolve(src);
      }
    };
    img.onerror = () => reject(new Error('Failed to load character sprite'));
    img.src = src;
  });

  inflightCutouts.set(cacheKey, work);
  work.finally(() => inflightCutouts.delete(cacheKey));
  return work;
}

function useTransparentCutout(mood: ToonMood): {cutoutUrl: string | null; failed: boolean} {
  const src = PLAYER_TOON_ASSETS[mood];
  const [cutoutUrl, setCutoutUrl] = useState<string | null>(
    () => cutoutCache.get(`${mood}:${src}`) ?? null,
  );
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setFailed(false);
    const cached = cutoutCache.get(`${mood}:${src}`);
    if (cached) {
      setCutoutUrl(cached);
      return;
    }

    // Pre-warm all 4 mood cutouts in the background so switching expressions is instant
    (Object.keys(PLAYER_TOON_ASSETS) as ToonMood[]).forEach((m) => {
      if (m !== mood) {
        createTransparentCutout(PLAYER_TOON_ASSETS[m], m).catch(() => {});
      }
    });

    createTransparentCutout(src, mood)
      .then((url) => {
        if (!cancelled) setCutoutUrl(url);
      })
      .catch(() => {
        if (!cancelled) setFailed(true);
      });

    return () => {
      cancelled = true;
    };
  }, [mood, src]);

  return {cutoutUrl, failed};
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
  const {cutoutUrl, failed} = useTransparentCutout(mood);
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
          {characterId !== 'card_kid' ? (
            <AnimatedOpponentAvatar
              id={characterId}
              mood={mood}
              isActiveTurn={activeTurn}
              useSeatedPose={true}
              className="w-full h-full drop-shadow-[0_4px_8px_rgba(0,0,0,0.55)]"
            />
          ) : (
            <AnimatePresence mode="wait">
              {cutoutUrl && !failed ? (
                <motion.img
                  key={`${mood}-cutout`}
                  src={cutoutUrl}
                  alt={`Player character ${meta.label} pose`}
                  referrerPolicy="no-referrer"
                  initial={{opacity: 0.35, scale: 0.94}}
                  animate={{opacity: 1, scale: 1}}
                  exit={{opacity: 0.35, scale: 0.94}}
                  transition={{duration: 0.16}}
                  className="w-full h-full object-contain object-bottom drop-shadow-[0_4px_8px_rgba(0,0,0,0.55)]"
                />
              ) : failed ? (
                <div className="w-20 h-20 flex items-center justify-center text-[#EED27E] font-display font-bold text-3xl drop-shadow">
                  ♠
                </div>
              ) : (
                <div className="w-full h-full opacity-0" aria-hidden="true" />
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
  const {cutoutUrl} = useTransparentCutout('idle');
  return cutoutUrl ? (
    <img
      src={cutoutUrl}
      alt="Card Kid"
      draggable={false}
      className={`${className} object-cover object-top select-none`}
    />
  ) : (
    <span className={`${className} inline-flex items-center justify-center text-[#EED27E] font-bold text-xs`}>
      ♠
    </span>
  );
}
