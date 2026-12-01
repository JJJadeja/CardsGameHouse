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
      <div className="max-w-5xl mx-auto px-4 sm:px-6 h-14 flex items-center justify-between gap-8">
        <button
          type="button"
          onClick={() => onSelectTab('lobby')}
          className="font-display text-lg font-bold tracking-tight text-[#F3D785] whitespace-nowrap shrink-0 cursor-pointer"
        >
          Deckhouse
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
