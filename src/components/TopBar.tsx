import type {ActiveTab} from '../types/game';
import {PWAInstallButton} from './PWAInstallButton';

interface TopBarProps {
  activeTab: ActiveTab;
  onSelectTab: (tab: ActiveTab) => void;
}

const NAV_ITEMS: {id: ActiveTab; label: string}[] = [
  {id: 'lobby', label: 'Games'},
  {id: 'opponents', label: 'Opponents'},
  {id: 'table', label: 'Table'},
  {id: 'customize', label: 'Customize'},
  {id: 'leaderboard', label: 'Ranks'},
];

export function TopBar({activeTab, onSelectTab}: TopBarProps) {
  return (
    <header className="sticky top-0 z-30 bg-[#071C15]/95 backdrop-blur-md border-b border-[#C9A44C]/25">
      <div className="max-w-5xl mx-auto px-4 sm:px-6 min-h-[60px] py-1.5 flex items-center justify-between gap-4 sm:gap-8">
        <button
          type="button"
          onClick={() => onSelectTab('lobby')}
          className="inline-flex items-center gap-2.5 whitespace-nowrap shrink-0 cursor-pointer group"
        >
          <svg
            viewBox="0 0 36 36"
            className="w-8 h-8 shrink-0 drop-shadow-[0_2px_6px_rgba(238,210,126,0.35)] transition-transform group-hover:scale-105"
            aria-hidden="true"
          >
            <defs>
              <linearGradient id="crestGold" x1="0" y1="0" x2="1" y2="1">
                <stop offset="0%" stopColor="#FFF4C2" />
                <stop offset="50%" stopColor="#E6BF5A" />
                <stop offset="100%" stopColor="#9B711F" />
              </linearGradient>
            </defs>
            <polygon
              points="18,2 32,10 32,26 18,34 4,26 4,10"
              fill="#0C2E21"
              stroke="url(#crestGold)"
              strokeWidth="1.6"
            />
            <rect
              x="9"
              y="9"
              width="12"
              height="16"
              rx="2"
              transform="rotate(-12 15 17)"
              fill="#0A251B"
              stroke="#C9A44C"
              strokeWidth="1.1"
            />
            <rect
              x="15"
              y="9"
              width="12"
              height="16"
              rx="2"
              transform="rotate(12 21 17)"
              fill="#0A251B"
              stroke="#C9A44C"
              strokeWidth="1.1"
            />
            <rect
              x="12"
              y="8"
              width="12"
              height="18"
              rx="2.2"
              fill="#113D2C"
              stroke="url(#crestGold)"
              strokeWidth="1.4"
            />
            <text x="18" y="20" textAnchor="middle" fontSize="11" fill="#FFF1B8">
              ♠
            </text>
          </svg>
          <span className="flex flex-col items-center leading-none">
            <span
              aria-hidden="true"
              className="text-[7px] tracking-[0.25em] text-[#EED27E]/75 font-semibold mb-0.5"
            >
              ✦ ♛ ✦
            </span>
            <span className="font-display text-lg font-extrabold tracking-tight bg-gradient-to-b from-[#FFF3C4] via-[#EED27E] to-[#BA8D32] bg-clip-text text-transparent">
              Deckhouse
            </span>
            <span className="text-[7.5px] tracking-[0.22em] text-[#EED27E]/70 font-semibold mt-0.5">
              ─ ♠ ♥ ♣ ♦ ─
            </span>
          </span>
        </button>

        <nav className="hidden md:flex items-center gap-6">
          {NAV_ITEMS.map((item) => {
            const isActive = activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onSelectTab(item.id)}
                className={`text-sm font-medium whitespace-nowrap shrink-0 py-1 border-b-2 transition-colors cursor-pointer ${
                  isActive
                    ? 'text-[#F3D785] border-[#F3D785]'
                    : 'text-emerald-100/75 border-transparent hover:text-white'
                }`}
              >
                {item.label}
              </button>
            );
          })}
        </nav>

        <div className="shrink-0">
          <PWAInstallButton />
        </div>
      </div>

      <nav className="flex md:hidden items-center justify-around px-2 pb-2 pt-1.5 border-t border-white/5">
        {NAV_ITEMS.map((item) => {
          const isActive = activeTab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => onSelectTab(item.id)}
              className={`text-xs font-medium whitespace-nowrap shrink-0 pb-0.5 border-b-2 ${
                isActive ? 'text-[#F3D785] border-[#F3D785]' : 'text-emerald-100/65 border-transparent'
              }`}
            >
              {item.label}
            </button>
          );
        })}
      </nav>
    </header>
  );
}
