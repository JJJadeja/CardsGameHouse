import {ArrowLeft, Check, RotateCw, Users} from 'lucide-react';
import {AnimatePresence, motion} from 'motion/react';
import {useMemo, useState} from 'react';
import type {Card, DeckCustomization, RoomTheme} from '../types/game';
import {PlayingCard} from './PlayingCard';

type SeatingStyle = 'medallion' | 'topdown' | 'bust';

interface RoomConfig {
  id: RoomTheme;
  label: string;
  tagline: string;
  accent: string;
  landscapeImageUrl: string;
  landscapeScale: number;
  landscapePivotY: string;
  dealerFilter: string;
  brassGradient: string;
  brassBorder: string;
  rivetColor: string;
}

interface MultiplayerSeatingSampleProps {
  activeRoom: RoomConfig;
  rooms: RoomConfig[];
  customization: DeckCustomization;
  onSelectRoomTheme: (theme: RoomTheme) => void;
}

interface SamplePlayer {
  seat: number;
  name: string;
  src: string;
  cardsLeft: number;
  line: string;
}

const RIVAL_ROSTER: Omit<SamplePlayer, 'seat'>[] = [
  {name: 'Exmen', src: '/assets/fouji/fouji_clean.png', cardsLeft: 6, line: 'Your move!'},
  {name: 'VM', src: '/assets/vm/vm_clean.png', cardsLeft: 5, line: 'Nice lead'},
  {name: 'Kano', src: '/assets/kano/kano_clean.png', cardsLeft: 6, line: 'Watching...'},
  {name: 'Jesal', src: '/assets/jesal/jesal_clean.png', cardsLeft: 4, line: 'Cut ready!'},
  {name: 'Munna', src: '/assets/munnabhai/munnabhai_clean.png', cardsLeft: 6, line: 'Easy win'},
  {name: 'Byte', src: '/assets/robot/robot_seat_clean.png', cardsLeft: 5, line: 'Odds: 68%'},
  {name: 'Card Kid', src: '/assets/card_kid/card_kid_clean.png', cardsLeft: 6, line: 'My turn!'},
];

const CENTER_TRICK: {seat: number; card: Card; rotate: number; dx: number; dy: number}[] = [
  {seat: 1, card: {id: 't-1', suit: 'spades', rank: 'K'}, rotate: -9, dx: -44, dy: 4},
  {seat: 3, card: {id: 't-2', suit: 'hearts', rank: 'Q'}, rotate: -3, dx: -15, dy: -6},
  {seat: 5, card: {id: 't-3', suit: 'spades', rank: 'A'}, rotate: 4, dx: 15, dy: -4},
  {seat: 7, card: {id: 't-4', suit: 'spades', rank: '9'}, rotate: 10, dx: 44, dy: 6},
];

const MY_HAND: Card[] = [
  {id: 'm-1', suit: 'hearts', rank: 'A'},
  {id: 'm-2', suit: 'hearts', rank: 'K'},
  {id: 'm-3', suit: 'diamonds', rank: 'J'},
  {id: 'm-4', suit: 'clubs', rank: '10'},
  {id: 'm-5', suit: 'spades', rank: '7'},
];

interface SeatAnchor {
  seat: number;
  leftPct: number;
  topPct: number;
  bubbleSide: 'left' | 'right';
  sizePx: number;
  fanAngle: number;
  fanDx: number;
  fanDy: number;
}

function getSeatAnchors(
  playerCount: 6 | 8,
  style: SeatingStyle,
  layout6: '2-1-2' | '1-3-1',
): SeatAnchor[] {
  if (style === 'medallion') {
    if (playerCount === 8) {
      // Positioned cleanly ON the curved wooden rim (zero floating busts, huge open felt!)
      return [
        {seat: 1, leftPct: 7.5, topPct: 67, bubbleSide: 'right', sizePx: 50, fanAngle: 18, fanDx: 32, fanDy: -4},
        {seat: 2, leftPct: 12, topPct: 43, bubbleSide: 'right', sizePx: 48, fanAngle: 28, fanDx: 30, fanDy: 4},
        {seat: 3, leftPct: 29, topPct: 29.5, bubbleSide: 'right', sizePx: 48, fanAngle: 12, fanDx: 0, fanDy: 28},
        {seat: 4, leftPct: 50, topPct: 26, bubbleSide: 'right', sizePx: 54, fanAngle: 0, fanDx: 0, fanDy: 30},
        {seat: 5, leftPct: 71, topPct: 29.5, bubbleSide: 'left', sizePx: 48, fanAngle: -12, fanDx: 0, fanDy: 28},
        {seat: 6, leftPct: 88, topPct: 43, bubbleSide: 'left', sizePx: 48, fanAngle: -28, fanDx: -30, fanDy: 4},
        {seat: 7, leftPct: 92.5, topPct: 67, bubbleSide: 'left', sizePx: 50, fanAngle: -18, fanDx: -32, fanDy: -4},
      ];
    }
    return [
      {seat: 1, leftPct: 8.5, topPct: 60, bubbleSide: 'right', sizePx: 52, fanAngle: 22, fanDx: 34, fanDy: 0},
      {seat: 2, leftPct: 24, topPct: 31, bubbleSide: 'right', sizePx: 50, fanAngle: 14, fanDx: 26, fanDy: 18},
      {seat: 3, leftPct: 50, topPct: 26, bubbleSide: 'right', sizePx: 56, fanAngle: 0, fanDx: 0, fanDy: 32},
      {seat: 4, leftPct: 76, topPct: 31, bubbleSide: 'left', sizePx: 50, fanAngle: -14, fanDx: -26, fanDy: 18},
      {seat: 5, leftPct: 91.5, topPct: 60, bubbleSide: 'left', sizePx: 52, fanAngle: -22, fanDx: -34, fanDy: 0},
    ];
  }

  if (style === 'topdown') {
    // True uniform oval compass spacing around a dedicated multiplayer table (no solo throne!)
    const total = playerCount;
    const rx = playerCount === 8 ? 42 : 40;
    const ry = 35;
    const cx = 50;
    const cy = 50;
    const anchors: SeatAnchor[] = [];
    for (let s = 1; s < total; s++) {
      // Spread clockwise from bottom-left (~142 deg) through top (270 deg) to bottom-right (~398 deg)
      const t = s / total;
      const angleRad = (90 + t * 360) * (Math.PI / 180);
      const x = cx + rx * Math.cos(angleRad);
      const y = cy + ry * Math.sin(angleRad);
      const isRight = x > 52;
      anchors.push({
        seat: s,
        leftPct: x,
        topPct: y,
        bubbleSide: isRight ? 'left' : 'right',
        sizePx: playerCount === 8 ? 50 : 54,
        fanAngle: isRight ? -20 : 20,
        fanDx: isRight ? -28 : 28,
        fanDy: y < 35 ? 24 : 2,
      });
    }
    return anchors;
  }

  // Bust style (previous prototype for direct side-by-side comparison)
  if (playerCount === 8) {
    return [
      {seat: 1, leftPct: 11.5, topPct: 62, bubbleSide: 'right', sizePx: 74, fanAngle: 0, fanDx: 0, fanDy: 0},
      {seat: 2, leftPct: 15.5, topPct: 33, bubbleSide: 'right', sizePx: 70, fanAngle: 0, fanDx: 0, fanDy: 0},
      {seat: 3, leftPct: 32, topPct: 18, bubbleSide: 'right', sizePx: 68, fanAngle: 0, fanDx: 0, fanDy: 0},
      {seat: 4, leftPct: 50, topPct: 15.5, bubbleSide: 'right', sizePx: 78, fanAngle: 0, fanDx: 0, fanDy: 0},
      {seat: 5, leftPct: 68, topPct: 18, bubbleSide: 'left', sizePx: 68, fanAngle: 0, fanDx: 0, fanDy: 0},
      {seat: 6, leftPct: 84.5, topPct: 33, bubbleSide: 'left', sizePx: 70, fanAngle: 0, fanDx: 0, fanDy: 0},
      {seat: 7, leftPct: 88.5, topPct: 62, bubbleSide: 'left', sizePx: 74, fanAngle: 0, fanDx: 0, fanDy: 0},
    ];
  }
  if (layout6 === '1-3-1') {
    return [
      {seat: 1, leftPct: 12, topPct: 48, bubbleSide: 'right', sizePx: 78, fanAngle: 0, fanDx: 0, fanDy: 0},
      {seat: 2, leftPct: 31, topPct: 18.5, bubbleSide: 'right', sizePx: 72, fanAngle: 0, fanDx: 0, fanDy: 0},
      {seat: 3, leftPct: 50, topPct: 16, bubbleSide: 'right', sizePx: 82, fanAngle: 0, fanDx: 0, fanDy: 0},
      {seat: 4, leftPct: 69, topPct: 18.5, bubbleSide: 'left', sizePx: 72, fanAngle: 0, fanDx: 0, fanDy: 0},
      {seat: 5, leftPct: 88, topPct: 48, bubbleSide: 'left', sizePx: 78, fanAngle: 0, fanDx: 0, fanDy: 0},
    ];
  }
  return [
    {seat: 1, leftPct: 12.5, topPct: 61, bubbleSide: 'right', sizePx: 78, fanAngle: 0, fanDx: 0, fanDy: 0},
    {seat: 2, leftPct: 19, topPct: 29, bubbleSide: 'right', sizePx: 74, fanAngle: 0, fanDx: 0, fanDy: 0},
    {seat: 3, leftPct: 50, topPct: 16, bubbleSide: 'right', sizePx: 86, fanAngle: 0, fanDx: 0, fanDy: 0},
    {seat: 4, leftPct: 81, topPct: 29, bubbleSide: 'left', sizePx: 74, fanAngle: 0, fanDx: 0, fanDy: 0},
    {seat: 5, leftPct: 87.5, topPct: 61, bubbleSide: 'left', sizePx: 78, fanAngle: 0, fanDx: 0, fanDy: 0},
  ];
}

export function MultiplayerSeatingSample({
  activeRoom,
  rooms,
  customization,
  onSelectRoomTheme,
}: MultiplayerSeatingSampleProps) {
  const [playerCount, setPlayerCount] = useState<6 | 8>(8);
  const [seatingStyle, setSeatingStyle] = useState<SeatingStyle>('topdown');
  const [layout6, setLayout6] = useState<'2-1-2' | '1-3-1'>('2-1-2');
  const [showTeams, setShowTeams] = useState<boolean>(true);
  const [activeTurn, setActiveTurn] = useState<number>(4);

  const anchors = useMemo(
    () => getSeatAnchors(playerCount, seatingStyle, layout6),
    [playerCount, seatingStyle, layout6],
  );
  const rivals = useMemo(
    () =>
      Array.from({length: playerCount - 1}, (_, i) => ({
        seat: i + 1,
        ...RIVAL_ROSTER[i % RIVAL_ROSTER.length],
      })),
    [playerCount],
  );

  const safeTurn = activeTurn % playerCount;
  const activeLabel =
    safeTurn === 0
      ? 'You (Seat 0)'
      : `${rivals.find((r) => r.seat === safeTurn)?.name ?? 'Bot'} (Seat ${safeTurn})`;

  const styleHint =
    seatingStyle === 'topdown'
      ? 'Best for 6–8P: clean oval party table with NO solo chair, uniform compass spacing, and maximum center space.'
      : seatingStyle === 'medallion'
        ? 'Poker-app style: crisp circular portraits tucked right onto the curved wooden rim (no floating bodies).'
        : 'Comparison only: full busts feel tighter on phone screens with 7 rivals and only 1 background chair.';

  return (
    <div className="space-y-4">
      {/* Compact Interactive Controls */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-3.5">
        <div className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-3.5 space-y-2.5">
          <div className="font-casino text-[11px] font-bold tracking-wider uppercase text-[#EED27E] flex items-center gap-1.5">
            <Users className="w-3.5 h-3.5" />
            1. Compare Seating Style
          </div>
          <div className="grid grid-cols-3 gap-1.5">
            {([
              {id: 'topdown', label: 'Top-Down Ring'},
              {id: 'medallion', label: 'Rail Medallions'},
              {id: 'bust', label: 'Full Busts'},
            ] as const).map((opt) => (
              <button
                key={opt.id}
                type="button"
                onClick={() => setSeatingStyle(opt.id)}
                className={`py-1.5 px-1.5 rounded-lg border text-[10.5px] font-bold cursor-pointer transition-colors leading-tight ${
                  seatingStyle === opt.id
                    ? 'bg-[#EED27E] text-[#1A1204] border-[#FFF3C4]'
                    : 'bg-[#1E1510] text-white/75 border-white/10 hover:border-[#EED27E]/45'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>
          <p className="text-[10px] text-emerald-100/75 leading-snug">{styleHint}</p>
        </div>

        <div className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-3.5 space-y-2.5">
          <div className="font-casino text-[11px] font-bold tracking-wider uppercase text-[#EED27E]">
            2. Players, Teams & Turn
          </div>
          <div className="flex items-center gap-2">
            {([6, 8] as const).map((cnt) => (
              <button
                key={cnt}
                type="button"
                onClick={() => {
                  setPlayerCount(cnt);
                  setActiveTurn(cnt === 8 ? 4 : 3);
                }}
                className={`flex-1 py-1.5 px-2 rounded-lg border text-xs font-bold cursor-pointer transition-colors ${
                  playerCount === cnt
                    ? 'bg-[#0F3325] text-[#F5DB89] border-[#EED27E]'
                    : 'bg-[#1E1510] text-white/75 border-white/10 hover:border-[#EED27E]/45'
                }`}
              >
                {cnt}P
              </button>
            ))}
            <button
              type="button"
              onClick={() => setShowTeams((v) => !v)}
              className={`flex-1 py-1.5 px-2 rounded-lg border text-[11px] font-bold cursor-pointer transition-colors ${
                showTeams
                  ? 'bg-[#064E3B] text-[#A7F3D0] border-[#34D399]/70'
                  : 'bg-[#1E1510] text-white/70 border-white/10'
              }`}
            >
              {showTeams ? 'Teams ON' : 'Teams OFF'}
            </button>
            <button
              type="button"
              onClick={() => setActiveTurn((prev) => (prev + 1) % playerCount)}
              className="py-1.5 px-2.5 rounded-lg bg-gradient-to-b from-[#F5DF8D] to-[#C28D22] border border-[#FFF6CF]/75 text-[#1E1205] text-[11px] font-black inline-flex items-center gap-1 cursor-pointer shadow"
            >
              <RotateCw className="w-3 h-3" />
              Turn
            </button>
          </div>
          {seatingStyle === 'bust' && playerCount === 6 && (
            <div className="flex items-center gap-1.5">
              {(['2-1-2', '1-3-1'] as const).map((fmt) => (
                <button
                  key={fmt}
                  type="button"
                  onClick={() => setLayout6(fmt)}
                  className={`flex-1 py-1 rounded-md border text-[10px] font-bold cursor-pointer ${
                    layout6 === fmt
                      ? 'bg-[#0F3325] text-[#F5DB89] border-[#EED27E]'
                      : 'bg-[#1E1510] text-white/65 border-white/10'
                  }`}
                >
                  6P: {fmt.replaceAll('-', '–')}
                </button>
              ))}
            </div>
          )}
          <p className="text-[10px] text-white/70">
            Active: <span className="font-bold text-[#F5DB89]">{activeLabel}</span> · Tap any seat to test turn glow.
          </p>
        </div>

        <div className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-3.5 space-y-2.5">
          <div className="font-casino text-[11px] font-bold tracking-wider uppercase text-[#EED27E]">
            3. Room Palette
          </div>
          <div className="grid grid-cols-2 gap-1.5">
            {rooms.map((room) => {
              const active = room.id === activeRoom.id;
              return (
                <button
                  key={room.id}
                  type="button"
                  onClick={() => onSelectRoomTheme(room.id)}
                  className={`py-1.5 px-2 rounded-lg border text-[10.5px] font-bold flex items-center justify-between gap-1 cursor-pointer transition-colors ${
                    active
                      ? 'bg-[#0F3325] text-[#F5DB89]'
                      : 'bg-[#1E1510] text-white/75 border-white/10 hover:border-[#EED27E]/40'
                  }`}
                  style={{borderColor: active ? room.accent : undefined}}
                >
                  <span className="truncate">{room.label}</span>
                  {active && <Check className="w-3 h-3 shrink-0" style={{color: room.accent}} />}
                </button>
              );
            })}
          </div>
        </div>
      </div>

      {/* Live 16:9 Stage */}
      <div className="flex justify-center">
        <div
          className="w-full max-w-[980px] aspect-[16/9] rounded-[28px] border-[7px] border-[#261D17] shadow-[0_32px_70px_rgba(0,0,0,0.85)] overflow-hidden relative select-none"
          style={
            seatingStyle === 'topdown'
              ? {
                  background:
                    'radial-gradient(circle at 50% 48%, #2C1D14 0%, #19100B 60%, #0C0705 100%)',
                }
              : undefined
          }
        >
          {seatingStyle === 'topdown' ? (
            /* Clean Top-Down Oval Multiplayer Table (zero solo center throne!) */
            <>
              <div
                aria-hidden="true"
                className="pointer-events-none absolute inset-0 opacity-20"
                style={{
                  backgroundImage:
                    'repeating-linear-gradient(90deg, rgba(238,210,126,0.08) 0px, rgba(238,210,126,0.08) 1px, transparent 1px, transparent 72px)',
                }}
              />
              {/* Outer polished mahogany stadium rim */}
              <div
                aria-hidden="true"
                className="pointer-events-none absolute left-1/2 top-1/2 -translate-x-1/2 -translate-y-1/2 w-[82%] h-[68%] rounded-[999px] shadow-[0_26px_60px_rgba(0,0,0,0.82),inset_0_2px_6px_rgba(255,236,195,0.28)]"
                style={{
                  background:
                    'linear-gradient(160deg, #6E3E1F 0%, #442410 48%, #2A1508 100%)',
                  border: '2px solid #8D5830',
                }}
              >
                {/* Inner emerald felt */}
                <div
                  className="absolute inset-[18px] rounded-[999px] shadow-[inset_0_10px_28px_rgba(0,0,0,0.68)]"
                  style={{
                    background:
                      'radial-gradient(ellipse at 50% 42%, #136B46 0%, #0B4B30 58%, #062D1D 100%)',
                    border: '1.5px solid rgba(238,210,126,0.42)',
                  }}
                >
                  {/* Subtle inner betting line */}
                  <div className="absolute inset-[16px] rounded-[999px] border border-[#EED27E]/22" />
                </div>
              </div>
            </>
          ) : (
            /* Existing Illustrated Club Room Background */
            <>
              <img
                src={activeRoom.landscapeImageUrl}
                alt={activeRoom.label}
                style={{
                  transform: `scale(${activeRoom.landscapeScale})`,
                  transformOrigin: `50% ${activeRoom.landscapePivotY}`,
                }}
                className="absolute inset-0 w-full h-full object-cover pointer-events-none transition-transform duration-300"
              />
              <div
                aria-hidden="true"
                className="pointer-events-none absolute inset-0"
                style={{
                  background:
                    'linear-gradient(180deg, rgba(0,0,0,0.58) 0%, rgba(0,0,0,0.06) 24%, rgba(0,0,0,0.06) 76%, rgba(0,0,0,0.72) 100%)',
                }}
              />
            </>
          )}

          {/* Header */}
          <div className="absolute top-2.5 left-4 right-4 z-30 flex items-center justify-between pointer-events-none">
            <div className="flex items-center gap-2">
              <span className="w-7 h-7 rounded-full bg-black/50 border border-[#EED27E]/35 flex items-center justify-center text-[#F3D785]">
                <ArrowLeft className="w-3.5 h-3.5" />
              </span>
              <div>
                <div className="font-casino text-[13.5px] font-extrabold text-[#F5DB89] leading-tight drop-shadow">
                  Chokdi · {playerCount} Players ·{' '}
                  {seatingStyle === 'topdown'
                    ? 'Top-Down Oval'
                    : seatingStyle === 'medallion'
                      ? 'Rail Medallions'
                      : 'Full Busts'}
                </div>
                <div className="text-[9px] text-white/80 leading-tight drop-shadow">
                  {seatingStyle === 'topdown'
                    ? 'Zero solo chair · Equal spacing for every seat'
                    : activeRoom.label}
                </div>
              </div>
            </div>
            <div className="px-2.5 py-1 rounded-full bg-[#150E0A]/85 border border-[#EED27E]/45 text-[9.5px] font-bold text-[#F3D785] shadow">
              Trump: ♠ Spades
            </div>
          </div>

          {/* Rival Seats */}
          {anchors.map((anchor) => {
            const rival = rivals.find((r) => r.seat === anchor.seat);
            if (!rival) return null;
            const isTurn = safeTurn === anchor.seat;
            const isAlly = anchor.seat % 2 === 0;
            const ringColor = isTurn
              ? '#F5D061'
              : showTeams
                ? isAlly
                  ? '#34D399'
                  : '#FB7185'
                : 'rgba(238,210,126,0.58)';

            if (seatingStyle === 'bust') {
              return (
                <motion.button
                  key={`bust-${playerCount}-${layout6}-${anchor.seat}`}
                  type="button"
                  initial={{opacity: 0, scale: 0.9}}
                  animate={{opacity: 1, scale: 1}}
                  onClick={() => setActiveTurn(anchor.seat)}
                  style={{
                    left: `${anchor.leftPct}%`,
                    top: `${anchor.topPct}%`,
                    transform: 'translate(-50%, -22%)',
                  }}
                  className={`absolute flex flex-col items-center cursor-pointer ${isTurn ? 'z-30' : 'z-20'}`}
                >
                  <AnimatePresence>
                    {isTurn && (
                      <motion.div
                        initial={{opacity: 0, scale: 0.85}}
                        animate={{opacity: 1, scale: 1}}
                        exit={{opacity: 0, scale: 0.88}}
                        className={`absolute top-1.5 z-40 px-2 py-[2px] rounded-full bg-[#1C120C]/95 border border-[#EED27E]/75 text-[9px] font-bold text-[#FFF3C4] shadow-lg whitespace-nowrap pointer-events-none ${
                          anchor.bubbleSide === 'right' ? 'left-[86%]' : 'right-[86%]'
                        }`}
                      >
                        {rival.line}
                      </motion.div>
                    )}
                  </AnimatePresence>
                  <div
                    className="relative flex items-end justify-center"
                    style={{width: `${anchor.sizePx}px`, height: `${anchor.sizePx}px`}}
                  >
                    <img
                      src={rival.src}
                      alt={rival.name}
                      style={{filter: activeRoom.dealerFilter}}
                      className="w-full h-full object-contain object-bottom drop-shadow-[0_8px_14px_rgba(0,0,0,0.72)] dealer-bottom-fade"
                    />
                    <span
                      className={`absolute -bottom-0.5 ${
                        anchor.bubbleSide === 'left' ? '-left-1' : '-right-1'
                      } min-w-[20px] h-[18px] px-1 rounded bg-[#0F2C1E]/95 border border-[#EED27E]/65 text-[8.5px] font-black text-[#FFF5D6] flex items-center justify-center shadow tabular-nums`}
                    >
                      {rival.cardsLeft}
                    </span>
                  </div>
                  <div
                    className={`relative -mt-1.5 flex items-center gap-1 px-2 py-[2px] rounded-md border shadow whitespace-nowrap ${
                      isTurn
                        ? 'text-[#231407] border-[#FFF3C4]'
                        : 'bg-[#1A120D]/92 text-[#F5E6C3] border-[#EED27E]/40'
                    }`}
                    style={isTurn ? {backgroundImage: activeRoom.brassGradient} : undefined}
                  >
                    <span
                      className="w-1.5 h-1.5 rounded-full shrink-0"
                      style={{backgroundColor: isTurn ? '#047857' : ringColor}}
                    />
                    <span className="font-casino text-[8.5px] font-black leading-none">
                      S{anchor.seat} · {rival.name}
                    </span>
                  </div>
                </motion.button>
              );
            }

            /* Pro Medallion Seat (used for BOTH Top-Down Ring and Rail Medallions!) */
            return (
              <motion.button
                key={`${seatingStyle}-${playerCount}-${anchor.seat}`}
                type="button"
                initial={{opacity: 0, scale: 0.86}}
                animate={{opacity: 1, scale: 1}}
                transition={{duration: 0.2}}
                onClick={() => setActiveTurn(anchor.seat)}
                style={{
                  left: `${anchor.leftPct}%`,
                  top: `${anchor.topPct}%`,
                  transform: 'translate(-50%, -50%)',
                }}
                className={`absolute flex flex-col items-center cursor-pointer group ${isTurn ? 'z-30' : 'z-20'}`}
              >
                {/* Tiny Inward Card-Back Fan */}
                <div
                  aria-hidden="true"
                  style={{
                    transform: `translate(${anchor.fanDx}px, ${anchor.fanDy}px) rotate(${anchor.fanAngle}deg)`,
                  }}
                  className="pointer-events-none absolute flex -space-x-2.5 opacity-95"
                >
                  {[0, 1].map((idx) => (
                    <span
                      key={idx}
                      className="w-[15px] h-[22px] rounded-[3px] bg-gradient-to-br from-[#0F4C33] to-[#062417] border border-[#EED27E]/60 shadow"
                    />
                  ))}
                </div>

                {/* Directional Speech Pill */}
                <AnimatePresence>
                  {isTurn && (
                    <motion.div
                      initial={{opacity: 0, scale: 0.82}}
                      animate={{opacity: 1, scale: 1}}
                      exit={{opacity: 0, scale: 0.86}}
                      transition={{duration: 0.15}}
                      className={`absolute top-1 z-40 px-2.5 py-[2px] rounded-full bg-[#1C120C]/95 border border-[#EED27E]/80 text-[9px] font-bold text-[#FFF3C4] shadow-lg whitespace-nowrap pointer-events-none ${
                        anchor.bubbleSide === 'right' ? 'left-[108%]' : 'right-[108%]'
                      }`}
                    >
                      {rival.line}
                    </motion.div>
                  )}
                </AnimatePresence>

                {/* Active Turn Glow */}
                {isTurn && (
                  <span
                    aria-hidden="true"
                    className="pointer-events-none absolute -top-2 w-16 h-16 rounded-full blur-md opacity-60"
                    style={{backgroundColor: '#F5D061'}}
                  />
                )}

                {/* Crisp Circular Face-Focused Medallion */}
                <div
                  className={`relative rounded-full overflow-hidden bg-gradient-to-b from-[#2A1D15] to-[#120C08] transition-transform duration-150 ${
                    isTurn ? 'scale-110 shadow-[0_0_18px_rgba(245,208,97,0.65)]' : 'group-hover:scale-105 shadow-[0_6px_14px_rgba(0,0,0,0.72)]'
                  }`}
                  style={{
                    width: `${anchor.sizePx}px`,
                    height: `${anchor.sizePx}px`,
                    border: `${isTurn ? 3 : 2}px solid ${ringColor}`,
                  }}
                >
                  <img
                    src={rival.src}
                    alt={rival.name}
                    style={{filter: activeRoom.dealerFilter}}
                    className="w-full h-full object-cover object-top scale-[1.35] translate-y-[12%]"
                  />
                </div>

                {/* Card Count Micro-Badge */}
                <span
                  className={`absolute top-0 ${
                    anchor.bubbleSide === 'left' ? '-left-1.5' : '-right-1.5'
                  } min-w-[18px] h-[16px] px-1 rounded-full bg-[#0F2C1E] border border-[#EED27E]/75 text-[8px] font-black text-[#FFF5D6] flex items-center justify-center shadow tabular-nums`}
                >
                  {rival.cardsLeft}
                </span>

                {/* Compact Nameplate Under Medallion */}
                <div
                  className={`relative -mt-1.5 flex items-center gap-1 px-2 py-[2px] rounded-full border shadow-[0_4px_10px_rgba(0,0,0,0.72)] whitespace-nowrap ${
                    isTurn
                      ? 'text-[#231407] border-[#FFF3C4]'
                      : 'bg-[#17100B]/95 text-[#F5E6C3] border-white/15'
                  }`}
                  style={isTurn ? {backgroundImage: activeRoom.brassGradient} : undefined}
                >
                  {showTeams && (
                    <span
                      className="w-1.5 h-1.5 rounded-full shrink-0"
                      style={{backgroundColor: isAlly ? '#34D399' : '#FB7185'}}
                    />
                  )}
                  <span className="font-casino text-[8.5px] font-black tracking-wide leading-none">
                    {rival.name}
                  </span>
                </div>
              </motion.button>
            );
          })}

          {/* Clear Unobstructed Center Felt Trick Area */}
          <div
            className={`absolute left-1/2 -translate-x-1/2 -translate-y-1/2 z-10 flex flex-col items-center gap-2 pointer-events-none ${
              seatingStyle === 'topdown' ? 'top-[50%]' : 'top-[56%]'
            }`}
          >
            <div className="px-2.5 py-[2px] rounded-full bg-black/38 border border-[#EED27E]/30 text-[8.5px] font-bold tracking-[0.14em] uppercase text-[#F5DB89]/90">
              Center Trick · Unobstructed
            </div>
            <div className="relative w-[170px] h-[78px] flex items-center justify-center">
              {CENTER_TRICK.map((t) => (
                <div
                  key={t.card.id}
                  style={{
                    transform: `translate(${t.dx}px, ${t.dy}px) rotate(${t.rotate}deg)`,
                  }}
                  className="absolute drop-shadow-[0_6px_12px_rgba(0,0,0,0.58)]"
                >
                  <PlayingCard
                    card={t.card}
                    cardBack={customization.cardBack}
                    cardFace={customization.cardFace}
                    size="sm"
                  />
                </div>
              ))}
            </div>
          </div>

          {/* Seat 0 (YOU) First-Person Bottom Hand */}
          <div
            onClick={() => setActiveTurn(0)}
            className="absolute bottom-[46px] left-1/2 -translate-x-1/2 z-30 flex flex-col items-center cursor-pointer"
          >
            <div className="flex items-end -space-x-2.5 drop-shadow-[0_12px_18px_rgba(0,0,0,0.72)]">
              {MY_HAND.map((card, i) => {
                const tilt = (i - 2) * 5;
                const lift = Math.abs(i - 2) * 2.5;
                return (
                  <div
                    key={card.id}
                    style={{transform: `translateY(${lift}px) rotate(${tilt}deg)`}}
                    className={`transition-transform duration-150 ${
                      safeTurn === 0 ? 'hover:-translate-y-2' : ''
                    }`}
                  >
                    <PlayingCard
                      card={card}
                      cardBack={customization.cardBack}
                      cardFace={customization.cardFace}
                      playable={safeTurn === 0}
                      size="sm"
                    />
                  </div>
                );
              })}
            </div>
            {safeTurn === 0 && (
              <span className="mt-1 px-2.5 py-[1px] rounded-full bg-[#EED27E] text-[#1C1205] text-[8.5px] font-black tracking-wider uppercase shadow">
                Your Turn · Tap Card
              </span>
            )}
          </div>

          {/* Bottom Console Strip */}
          <div className="absolute bottom-2 left-6 right-6 z-20 px-4 py-1 rounded-xl bg-gradient-to-b from-[#281A12]/95 to-[#130C08]/96 border border-[#EED27E]/45 shadow-[0_6px_16px_rgba(0,0,0,0.7)] flex items-center justify-between text-[9.5px]">
            <div className="flex items-center gap-2">
              <span className="text-[7px] font-bold tracking-[0.12em] uppercase text-[#EED27E]/65">You</span>
              <span className="font-casino font-bold text-[#FFF3C4]">Seat 0</span>
              {showTeams && (
                <span className="px-1.5 py-[1px] rounded-full bg-[#064E3B] border border-[#34D399]/65 text-[7.5px] font-black text-[#A7F3D0] uppercase">
                  Ally (Green) vs Rival (Red)
                </span>
              )}
            </div>
            <span className="h-3.5 w-px bg-[#EED27E]/25" />
            <div className="text-white/90 font-bold">
              {playerCount}P ·{' '}
              {seatingStyle === 'topdown'
                ? 'Uniform Oval Ring'
                : seatingStyle === 'medallion'
                  ? 'Rail Medallions'
                  : 'Full Busts'}
            </div>
            <span className="h-3.5 w-px bg-[#EED27E]/25" />
            <div className="text-[#F5DB89] font-bold">
              {showTeams ? 'Tricks: 2 vs 1' : 'Round 1 of 4'}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
