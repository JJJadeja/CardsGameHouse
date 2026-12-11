import {ArrowUpDown} from 'lucide-react';
import type {CardArrangeStyle} from '../engine/cards';

const STYLE_LABELS: Record<CardArrangeStyle, string> = {
  color: 'Color ♠♥♣♦',
  sets: 'Set-Wise',
  sequences: 'Sequence',
  rank: 'By Rank',
};

interface ArrangeHandBarProps {
  styles: CardArrangeStyle[];
  activeStyle?: CardArrangeStyle | null;
  onArrange: (style: CardArrangeStyle) => void;
}

export function ArrangeHandBar({styles, activeStyle, onArrange}: ArrangeHandBarProps) {
  if (styles.length === 0) return null;

  return (
    <div className="inline-flex items-center gap-1.5 flex-wrap">
      <span className="inline-flex items-center gap-1 text-[11px] font-medium text-emerald-100/70 mr-0.5 whitespace-nowrap shrink-0">
        <ArrowUpDown className="w-3 h-3 text-[#EED27E]" />
        Arrange:
      </span>
      <div className="inline-flex items-center p-0.5 bg-black/35 rounded-lg border border-white/15">
        {styles.map((style) => {
          const active = activeStyle === style;
          return (
            <button
              key={style}
              type="button"
              onClick={() => onArrange(style)}
              className={`px-2.5 py-1 rounded-md text-[11px] font-bold whitespace-nowrap shrink-0 transition-colors cursor-pointer ${
                active
                  ? 'bg-[#EED27E] text-[#1A1306]'
                  : 'text-emerald-100/85 hover:text-white hover:bg-white/10'
              }`}
            >
              {STYLE_LABELS[style]}
            </button>
          );
        })}
      </div>
    </div>
  );
}
