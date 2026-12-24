import {Clock, RotateCcw, Settings, Sparkles, X} from 'lucide-react';
import {useEffect} from 'react';
import type {
  DeckCustomization,
  GameMode,
  PerGameSettings,
  TableSpeed,
  TurnTimerDuration,
  UnoTwistSettings,
} from '../types/game';
import {getBasePacing} from '../utils/gamePacing';
import {DEFAULT_UNO_TWISTS, getEffectiveGameSettings} from '../utils/storage';
import {triggerHaptic} from '../utils/feedback';

interface GameSettingsModalProps {
  gameMode: GameMode;
  gameTitle: string;
  customization: DeckCustomization;
  onUpdateCustomization: (next: DeckCustomization) => void;
  onClose: () => void;
}

const UNO_TWIST_ITEMS: {
  key: keyof UnoTwistSettings;
  title: string;
  desc: string;
  badge: string;
}[] = [
  {
    key: 'stacking',
    title: 'Stacking +2 / +4 / +6',
    desc: 'Chain draw penalties onto the next player instead of drawing immediately.',
    badge: 'RULE',
  },
  {
    key: 'swapHands',
    title: 'Wild Swap Hands',
    desc: 'Adds 2 Wild Swap cards — trade your entire hand with any player.',
    badge: '+2 CARDS',
  },
  {
    key: 'shuffleHands',
    title: 'Wild Shuffle All Hands',
    desc: 'Adds 2 Wild Shuffle cards — mix and re-deal every player’s cards evenly.',
    badge: '+2 CARDS',
  },
  {
    key: 'sevenZero',
    title: '7–0 Hand Twist',
    desc: '7 swaps hands with a chosen player · 0 rotates every hand around the table.',
    badge: 'RULE',
  },
  {
    key: 'wildPlus6',
    title: 'Wild Draw +6',
    desc: 'Adds 2 Wild +6 cards for huge comeback swings and color changes.',
    badge: '+2 CARDS',
  },
  {
    key: 'skipEveryone',
    title: 'Skip Everyone',
    desc: 'Adds 4 Skip Everyone cards (1 per color) — skip all rivals & play again.',
    badge: '+4 CARDS',
  },
];

export function GameSettingsModal({
  gameMode,
  gameTitle,
  customization,
  onUpdateCustomization,
  onClose,
}: GameSettingsModalProps) {
  const effective = getEffectiveGameSettings(customization, gameMode);
  const basePacing = getBasePacing(gameMode);
  const currentOverride = customization.perGameSettings?.[gameMode] ?? {};

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  const patchGameSettings = (patch: Partial<PerGameSettings>) => {
    triggerHaptic('tap', customization.hapticsEnabled);
    const nextOverride: PerGameSettings = {
      ...currentOverride,
      ...patch,
    };
    onUpdateCustomization({
      ...customization,
      perGameSettings: {
        ...(customization.perGameSettings ?? {}),
        [gameMode]: nextOverride,
      },
    });
  };

  const toggleUnoTwist = (key: keyof UnoTwistSettings) => {
    const merged: UnoTwistSettings = {
      ...DEFAULT_UNO_TWISTS,
      ...(currentOverride.unoTwists ?? {}),
    };
    patchGameSettings({
      unoTwists: {
        ...merged,
        [key]: !merged[key],
      },
    });
  };

  const resetToDefaults = () => {
    triggerHaptic('tap', customization.hapticsEnabled);
    const nextMap = {...(customization.perGameSettings ?? {})};
    delete nextMap[gameMode];
    onUpdateCustomization({
      ...customization,
      perGameSettings: nextMap,
    });
  };

  const enabledTwistCount = Object.values(effective.unoTwists).filter(Boolean).length;

  return (
    <div
      className="fixed inset-0 z-50 bg-black/75 backdrop-blur-[2px] flex items-center justify-center p-4"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md max-h-[88vh] overflow-y-auto rounded-2xl border-2 border-[#EED27E]/70 bg-[#0A251C] text-white shadow-2xl p-5 space-y-4"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-3 border-b border-white/10 pb-3">
          <div className="min-w-0">
            <div className="inline-flex items-center gap-1.5 text-[11px] font-semibold text-[#EED27E]">
              <Settings className="w-3.5 h-3.5" />
              <span>{basePacing.categoryLabel} · Game Settings</span>
            </div>
            <h3 className="font-display text-lg font-bold tracking-wide truncate mt-0.5">
              {gameTitle}
            </h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close settings"
            className="p-1.5 rounded-lg bg-white/10 hover:bg-white/20 text-white cursor-pointer shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Game-Specific Table Speed */}
        <div className="space-y-2">
          <div className="flex items-center justify-between text-xs">
            <span className="font-semibold text-[#F3D785]">Bot Speed for {gameTitle}</span>
            <span className="text-[11px] text-emerald-100/70">
              {currentOverride.tableSpeed ? 'Custom' : 'Global default'}
            </span>
          </div>
          <div className="grid grid-cols-3 gap-2">
            {(
              [
                {id: 'relaxed', label: 'Relaxed', note: 'Slow & clear'},
                {id: 'normal', label: 'Normal', note: 'Balanced'},
                {id: 'fast', label: 'Fast', note: 'Brisk play'},
              ] as {id: TableSpeed; label: string; note: string}[]
            ).map((opt) => {
              const active = effective.tableSpeed === opt.id;
              return (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => patchGameSettings({tableSpeed: opt.id})}
                  className={`p-2.5 rounded-xl border text-center transition-colors cursor-pointer ${
                    active
                      ? 'border-[#EED27E] bg-[#0F3325] text-[#FFF4CE]'
                      : 'border-white/10 bg-white/5 text-slate-300 hover:border-white/25'
                  }`}
                >
                  <div className="text-xs font-bold">{opt.label}</div>
                  <div className="text-[10px] opacity-75">{opt.note}</div>
                </button>
              );
            })}
          </div>
        </div>

        {/* Action & Penalty Pause + Turn Timer */}
        <div className="space-y-2.5">
          <button
            type="button"
            onClick={() => patchGameSettings({pauseOnAction: !effective.pauseOnAction})}
            className="w-full flex items-center justify-between p-3 rounded-xl border border-white/10 bg-white/5 hover:bg-white/10 cursor-pointer"
          >
            <div className="text-left">
              <div className="text-sm font-medium text-white">Action &amp; Penalty Pause</div>
              <div className="text-[11px] text-emerald-100/65">
                Hold briefly on +2/+4, swaps, Thoso &amp; trick wins
              </div>
            </div>
            <span
              className={`text-xs font-bold px-2 py-0.5 rounded-md ${
                effective.pauseOnAction
                  ? 'bg-emerald-500/20 text-emerald-300'
                  : 'bg-white/10 text-slate-400'
              }`}
            >
              {effective.pauseOnAction ? 'ON' : 'OFF'}
            </span>
          </button>

          <button
            type="button"
            onClick={() => patchGameSettings({turnTimerEnabled: !effective.turnTimerEnabled})}
            className="w-full flex items-center justify-between p-3 rounded-xl border border-white/10 bg-white/5 hover:bg-white/10 cursor-pointer"
          >
            <div className="text-left">
              <div className="inline-flex items-center gap-1.5 text-sm font-medium text-white">
                <Clock className="w-3.5 h-3.5 text-[#EED27E]" />
                <span>Turn Timer</span>
              </div>
              <div className="text-[11px] text-emerald-100/65">
                Optional live countdown on your turn
              </div>
            </div>
            <span
              className={`text-xs font-bold px-2 py-0.5 rounded-md ${
                effective.turnTimerEnabled
                  ? 'bg-emerald-500/20 text-emerald-300'
                  : 'bg-white/10 text-slate-400'
              }`}
            >
              {effective.turnTimerEnabled ? 'ON' : 'OFF'}
            </span>
          </button>

          {effective.turnTimerEnabled && (
            <div className="grid grid-cols-4 gap-2 pt-0.5">
              {([10, 15, 20, 30] as TurnTimerDuration[]).map((sec) => {
                const active = effective.turnTimerSeconds === sec;
                return (
                  <button
                    key={sec}
                    type="button"
                    onClick={() => patchGameSettings({turnTimerSeconds: sec})}
                    className={`py-2 rounded-xl border text-xs font-bold tabular-nums cursor-pointer transition-colors ${
                      active
                        ? 'border-[#EED27E] bg-[#EED27E] text-[#1A1204]'
                        : 'border-white/10 bg-white/5 text-white hover:border-white/25'
                    }`}
                  >
                    {sec}s
                  </button>
                );
              })}
            </div>
          )}
        </div>

        {/* UNO-Specific Twist Cards & House Rules */}
        {gameMode === 'uno' && (
          <div className="space-y-2.5 pt-2 border-t border-white/10">
            <div className="flex items-center justify-between">
              <div className="inline-flex items-center gap-1.5 text-xs font-bold text-[#F3D785]">
                <Sparkles className="w-3.5 h-3.5" />
                <span>UNO Twist Cards &amp; Rules</span>
              </div>
              <span className="text-[11px] text-emerald-200/80 tabular-nums">
                {enabledTwistCount}/6 active
              </span>
            </div>

            <div className="space-y-2">
              {UNO_TWIST_ITEMS.map((item) => {
                const on = effective.unoTwists[item.key];
                return (
                  <button
                    key={item.key}
                    type="button"
                    onClick={() => toggleUnoTwist(item.key)}
                    className={`w-full flex items-start justify-between gap-3 p-3 rounded-xl border text-left transition-colors cursor-pointer ${
                      on
                        ? 'border-[#EED27E]/80 bg-[#123B2B]'
                        : 'border-white/10 bg-white/5 hover:bg-white/10'
                    }`}
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-2 flex-wrap">
                        <span className="text-xs font-bold text-white">{item.title}</span>
                        <span className="text-[9px] font-bold px-1.5 py-0.5 rounded bg-[#EED27E]/15 text-[#F3D785]">
                          {item.badge}
                        </span>
                      </div>
                      <p className="text-[11px] text-emerald-100/70 mt-0.5 leading-snug">
                        {item.desc}
                      </p>
                    </div>
                    <span
                      className={`shrink-0 mt-0.5 text-[10px] font-extrabold px-2 py-0.5 rounded-md ${
                        on
                          ? 'bg-[#EED27E] text-[#1A1204]'
                          : 'bg-white/10 text-slate-400'
                      }`}
                    >
                      {on ? 'ON' : 'OFF'}
                    </span>
                  </button>
                );
              })}
            </div>
          </div>
        )}

        <div className="flex items-center justify-between gap-3 pt-2 border-t border-white/10">
          <button
            type="button"
            onClick={resetToDefaults}
            disabled={!effective.hasOverride}
            className={`inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-semibold border transition-colors ${
              effective.hasOverride
                ? 'border-white/20 bg-white/5 text-emerald-100 hover:bg-white/15 cursor-pointer'
                : 'border-white/5 bg-white/5 text-white/30 cursor-not-allowed'
            }`}
          >
            <RotateCcw className="w-3.5 h-3.5" />
            <span>Reset</span>
          </button>
          <button
            type="button"
            onClick={onClose}
            className="px-5 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] font-display font-bold text-xs tracking-wide cursor-pointer shadow"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
}
