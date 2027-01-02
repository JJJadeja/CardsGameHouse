import type {ActiveTab} from '../types/game';
import {PWAInstallButton} from './PWAInstallButton';

interface TopBarProps {
  activeTab: ActiveTab;
  showPovSample?: boolean;
  showIconPreview?: boolean;
  onOpenPovSample?: () => void;
  onOpenIconPreview?: () => void;
  onSelectTab: (tab: ActiveTab) => void;
}

const NAV_ITEMS: {id: ActiveTab; label: string}[] = [
  {id: 'lobby', label: 'Games'},
  {id: 'opponents', label: 'Opponents'},
  {id: 'table', label: 'Table'},
  {id: 'customize', label: 'Customize'},
  {id: 'leaderboard', label: 'Ranks'},
];

export function TopBar({
  activeTab,
  showPovSample,
  showIconPreview,
  onOpenPovSample,
  onOpenIconPreview,
  onSelectTab,
}: TopBarProps) {
  return (
    <header className="sticky top-0 z-30 bg-[#071C15]/95 backdrop-blur-md border-b border-[#C9A44C]/25">
      <div className="max-w-5xl mx-auto px-4 sm:px-6 min-h-[60px] py-1.5 flex items-center justify-between gap-4 sm:gap-8">
        <button
          type="button"
          onClick={() => onSelectTab('lobby')}
          className="inline-flex items-center gap-2.5 whitespace-nowrap shrink-0 cursor-pointer group"
        >
          <img
            src="/pwa-192x192.png"
            alt="Club Regale crest"
            referrerPolicy="no-referrer"
            className="w-9 h-9 rounded-[22%] ring-1 ring-[#EED27E]/55 shadow-[0_2px_8px_rgba(238,210,126,0.3)] shrink-0 transition-transform group-hover:scale-105"
          />
          <span className="flex flex-col items-center leading-none">
            <span
              aria-hidden="true"
              className="text-[7px] tracking-[0.25em] text-[#EED27E]/75 font-semibold mb-0.5"
            >
              ✦ ♛ ✦
            </span>
            <span className="font-display text-lg font-extrabold tracking-[0.02em] bg-gradient-to-b from-[#FFF3C4] via-[#EED27E] to-[#BA8D32] bg-clip-text text-transparent">
              Club Regale
            </span>
            <span className="text-[7.5px] tracking-[0.22em] text-[#EED27E]/70 font-semibold mt-0.5">
              ─ ♠ ♥ ♣ ♦ ─
            </span>
          </span>
        </button>

        <nav className="hidden md:flex items-center gap-5">
          {NAV_ITEMS.map((item) => {
            const isActive = !showPovSample && !showIconPreview && activeTab === item.id;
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
          {onOpenIconPreview && (
            <button
              type="button"
              onClick={onOpenIconPreview}
              className={`text-xs font-bold whitespace-nowrap shrink-0 px-2.5 py-1 rounded-lg border transition-colors cursor-pointer ${
                showIconPreview
                  ? 'bg-[#EED27E] text-[#1A1204] border-[#EED27E]'
                  : 'bg-[#1E1510] text-[#EED27E] border-[#EED27E]/45 hover:border-[#EED27E]'
              }`}
            >
              Icons
            </button>
          )}
          {onOpenPovSample && (
            <button
              type="button"
              onClick={onOpenPovSample}
              className={`text-xs font-bold whitespace-nowrap shrink-0 px-2.5 py-1 rounded-lg border transition-colors cursor-pointer ${
                showPovSample
                  ? 'bg-[#EED27E] text-[#1A1204] border-[#EED27E]'
                  : 'bg-[#1E1510] text-[#EED27E] border-[#EED27E]/45 hover:border-[#EED27E]'
              }`}
            >
              POV Sample
            </button>
          )}
        </nav>

        <div className="flex items-center gap-2 shrink-0">
          {onOpenIconPreview && (
            <button
              type="button"
              onClick={onOpenIconPreview}
              className={`md:hidden text-[11px] font-bold whitespace-nowrap shrink-0 px-2.5 py-1 rounded-lg border transition-colors cursor-pointer ${
                showIconPreview
                  ? 'bg-[#EED27E] text-[#1A1204] border-[#EED27E]'
                  : 'bg-[#1E1510] text-[#EED27E] border-[#EED27E]/55'
              }`}
            >
              Icons
            </button>
          )}
          <PWAInstallButton />
        </div>
      </div>

      <nav className="flex md:hidden items-center justify-around px-2 pb-2 pt-1.5 border-t border-white/5 overflow-x-auto gap-2">
        {NAV_ITEMS.map((item) => {
          const isActive = !showPovSample && !showIconPreview && activeTab === item.id;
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
        {onOpenPovSample && (
          <button
            type="button"
            onClick={onOpenPovSample}
            className={`text-[10.5px] font-bold whitespace-nowrap shrink-0 px-2 py-0.5 rounded border ${
              showPovSample
                ? 'bg-[#EED27E] text-[#1A1204] border-[#EED27E]'
                : 'text-[#EED27E] border-[#EED27E]/45'
            }`}
          >
            POV
          </button>
        )}
      </nav>
    </header>
  );
}
