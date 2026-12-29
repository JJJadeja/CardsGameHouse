import {SUIT_SYMBOL} from '../engine/cards';
import type {Card, CardFaceStyle} from '../types/game';

export interface ShowdownHandEntry {
  name: string;
  cards: Card[];
  scoreLabel: string;
  isWinner?: boolean;
  subtitle?: string;
}

interface ShowdownHandsStripProps {
  entries: ShowdownHandEntry[];
  cardFace?: CardFaceStyle;
  title?: string;
}

function miniCardSurfaceClasses(cardFace: CardFaceStyle | undefined, isWinner: boolean): string {
  const border = isWinner ? 'border-[#EED27E]/85' : 'border-black/25';
  switch (cardFace) {
    case 'porcelain':
      return `bg-[#F5F7FA] ${border}`;
    case 'night_slate':
      return `bg-[#1B1F29] border-[#EED27E]/35`;
    default:
      return `bg-[#FFFDF7] ${border}`;
  }
}

function miniCardTextColor(suit: Card['suit'], cardFace: CardFaceStyle | undefined): string {
  const isDark = cardFace === 'night_slate';
  if (cardFace === 'four_color') {
    if (suit === 'hearts') return 'text-red-600';
    if (suit === 'diamonds') return 'text-blue-600';
    if (suit === 'clubs') return 'text-emerald-700';
    return 'text-slate-900';
  }
  const isRed = suit === 'hearts' || suit === 'diamonds';
  if (isRed) return isDark ? 'text-rose-400' : 'text-red-600';
  return isDark ? 'text-slate-100' : 'text-slate-900';
}

export function ShowdownHandsStrip({
  entries,
  cardFace = 'ivory',
  title = 'All Hands · Showdown',
}: ShowdownHandsStripProps) {
  if (!entries || entries.length === 0) return null;

  return (
    <div className="space-y-2 text-left max-h-72 overflow-y-auto pr-0.5">
      <div className="text-[10px] font-bold tracking-[0.14em] uppercase text-[#EED27E]/90 px-0.5">
        {title}
      </div>
      {entries.map((entry, idx) => (
        <div
          key={`${entry.name}-${idx}`}
          className={`rounded-xl px-2.5 py-2 space-y-1.5 border ${
            entry.isWinner
              ? 'bg-[#281D0A]/90 border-[#EED27E]/80'
              : 'bg-[#17110B]/85 border-white/15'
          }`}
        >
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-1.5 min-w-0">
              <span
                className={`text-xs font-extrabold truncate ${
                  entry.isWinner ? 'text-[#F3D785]' : 'text-[#F3E7CE]'
                }`}
              >
                {entry.name}
              </span>
              {entry.isWinner && (
                <span className="shrink-0 rounded px-1.5 py-0.5 text-[9px] font-black tracking-wide bg-[#EED27E] text-[#1A1306]">
                  WIN
                </span>
              )}
            </div>
            <div className="text-right shrink-0">
              <div
                className={`text-[11px] font-bold leading-tight ${
                  entry.isWinner ? 'text-emerald-300' : 'text-amber-100/85'
                }`}
              >
                {entry.scoreLabel}
              </div>
              {entry.subtitle && (
                <div className="text-[10px] font-medium text-[#EED27E]/80 leading-tight">
                  {entry.subtitle}
                </div>
              )}
            </div>
          </div>

          {entry.cards.length > 0 ? (
            <div className="flex flex-wrap gap-1">
              {entry.cards.map((c) => {
                const colorClass = miniCardTextColor(c.suit, cardFace);
                const suitGlyph = SUIT_SYMBOL[c.suit];
                return (
                  <div
                    key={c.id}
                    className={`w-8 h-11 sm:w-9 sm:h-12 rounded-[5px] border shadow-sm flex flex-col items-center justify-between py-0.5 px-0.5 leading-none select-none ${miniCardSurfaceClasses(
                      cardFace,
                      Boolean(entry.isWinner),
                    )} ${colorClass}`}
                    title={`${c.rank}${suitGlyph}`}
                  >
                    <span className="self-start text-[9px] sm:text-[10px] font-black tracking-tighter">
                      {c.rank}
                    </span>
                    <span className="text-[13px] sm:text-[14px] leading-none">{suitGlyph}</span>
                    <span className="self-end text-[7px] font-bold opacity-75">{suitGlyph}</span>
                  </div>
                );
              })}
            </div>
          ) : (
            <div className="text-[11px] font-semibold text-emerald-300/90 italic">
              No cards left (Out!)
            </div>
          )}
        </div>
      ))}
    </div>
  );
}
