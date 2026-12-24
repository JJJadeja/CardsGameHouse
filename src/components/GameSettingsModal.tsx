import {Clock, RotateCcw, Settings, SlidersHorizontal, Sparkles, X} from 'lucide-react';
import {useEffect} from 'react';
import type {
  DeckCustomization,
  GameMode,
  PerGameSettings,
  SpiderSuits,
  TableSpeed,
  TurnTimerDuration,
  UnoTwistSettings,
} from '../types/game';
import {getBasePacing} from '../utils/gamePacing';
import {DEFAULT_UNO_TWISTS, getEffectiveSpiderSuits, getEffectiveUnoTwists} from '../utils/storage';
import {triggerHaptic} from '../utils/feedback';

export function hasSpecificGameSettings(_mode: GameMode): boolean {
  return true;
}

export function hasActiveSpecificGameSettings(
  customization: DeckCustomization,
  mode: GameMode,
): boolean {
  const ov = customization.perGameSettings?.[mode];
  if (!ov) return false;
  const hasPacingOverride =
    ov.tableSpeed !== undefined ||
    ov.pauseOnAction !== undefined ||
    ov.turnTimerEnabled !== undefined ||
    ov.turnTimerSeconds !== undefined;
  const hasTwists =
    mode === 'uno' && Object.values(getEffectiveUnoTwists(customization)).some(Boolean);
  const hasSpiderCustom =
    mode === 'spider' && ov.spiderSuits !== undefined && ov.spiderSuits !== 2;
  return hasPacingOverride || hasTwists || hasSpiderCustom;
}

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
  const unoTwists = getEffectiveUnoTwists(customization);
  const spiderSuits = getEffectiveSpiderSuits(customization);
  const currentOverride = customization.perGameSettings?.[gameMode] ?? {};
  const enabledTwistCount = Object.values(unoTwists).filter(Boolean).length;
  const hasAnyActive = hasActiveSpecificGameSettings(customization, gameMode);
  const categoryLabel = getBasePacing(gameMode).categoryLabel;

  const effectiveTimerOn =
    currentOverride.turnTimerEnabled ?? customization.turnTimerEnabled ?? false;
  const effectiveTimerSec: TurnTimerDuration =
    currentOverride.turnTimerSeconds ?? customization.turnTimerSeconds ?? 20;

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  const commitOverride = (patch: Partial<PerGameSettings>) => {
    triggerHaptic('tap', customization.hapticsEnabled);
    const merged: PerGameSettings = {
      ...currentOverride,
      ...patch,
    };

    // Strip undefined keys cleanly so empty overrides don't leave active dot on card
    (Object.keys(merged) as (keyof PerGameSettings)[]).forEach((k) => {
      if (merged[k] === undefined) {
        delete merged[k];
      }
    });

    if (
      merged.unoTwists &&
      !Object.values({...DEFAULT_UNO_TWISTS, ...merged.unoTwists}).some(Boolean)
    ) {
      delete merged.unoTwists;
    }

    const nextMap = {...(customization.perGameSettings ?? {})};
    if (Object.keys(merged).length === 0) {
      delete nextMap[gameMode];
    } else {
      nextMap[gameMode] = merged;
    }

    onUpdateCustomization({
      ...customization,
      perGameSettings: nextMap,
    });
  };

  const toggleUnoTwist = (key: keyof UnoTwistSettings) => {
    const merged: UnoTwistSettings = {
      ...DEFAULT_UNO_TWISTS,
      ...(currentOverride.unoTwists ?? {}),
    };
    commitOverride({
      unoTwists: {
        ...merged,
        [key]: !merged[key],
      },
    });
  };

  const resetGameToGlobal = () => {
    triggerHaptic('tap', customization.hapticsEnabled);
    const nextMap = {...(customization.perGameSettings ?? {})};
    delete nextMap[gameMode];
    onUpdateCustomization({
      ...customization,
      perGameSettings: nextMap,
    });
  };

  const globalSpeedLabel =
    customization.tableSpeed === 'relaxed'
      ? 'Relaxed'
      : customization.tableSpeed === 'fast'
        ? 'Fast'
        : 'Normal';
  const globalPauseLabel = (customization.pauseOnAction ?? true) ? 'On' : 'Off';
  const globalTimerLabel = customization.turnTimerEnabled
    ? `${customization.turnTimerSeconds ?? 20}s`
    : 'Off';

  return (
    <div
      className="fixed inset-0 z-50 bg-black/75 backdrop-blur-[2px] flex items-center justify-center p-4"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md max-h-[88vh] overflow-y-auto rounded-2xl border-2 border-[#EED27E]/75 bg-[#150E0A] text-white shadow-2xl p-5 space-y-4"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-start justify-between gap-3 border-b border-[#EED27E]/15 pb-3">
          <div className="min-w-0">
            <div className="inline-flex items-center gap-1.5 text-[11px] font-semibold text-[#EED27E]">
              <Settings className="w-3.5 h-3.5" />
              <span>{categoryLabel} · Only This Game</span>
            </div>
            <h3 className="font-display text-lg font-bold tracking-wide truncate mt-0.5">
              {gameTitle} Settings
            </h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close settings"
            className="p-1.5 rounded-lg bg-[#1E1510] hover:bg-[#2A1E16] border border-[#EED27E]/25 text-[#EED27E] cursor-pointer shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* UNO-specific Twist Cards & House Rules */}
        {gameMode === 'uno' && (
          <div className="space-y-2.5 pb-3 border-b border-[#EED27E]/15">
            <div className="flex items-center justify-between">
              <div className="inline-flex items-center gap-1.5 text-xs font-bold text-[#F3D785]">
                <Sparkles className="w-3.5 h-3.5" />
                <span>UNO Twist Cards &amp; House Rules</span>
              </div>
              <span className="text-[11px] text-white/65 tabular-nums">
                {enabledTwistCount}/6 active
              </span>
            </div>

            <div className="space-y-2">
              {UNO_TWIST_ITEMS.map((item) => {
                const on = unoTwists[item.key];
                return (
                  <button
                    key={item.key}
                    type="button"
                    onClick={() => toggleUnoTwist(item.key)}
                    className={`w-full flex items-start justify-between gap-3 p-3 rounded-xl border text-left transition-colors cursor-pointer ${
                      on
                        ? 'border-[#EED27E]/85 bg-[#0F3325]'
                        : 'border-[#EED27E]/18 bg-[#1E1510] hover:border-[#EED27E]/45'
                    }`}
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-2 flex-wrap">
                        <span className="text-xs font-bold text-white">{item.title}</span>
                        <span className="text-[9px] font-bold px-1.5 py-0.5 rounded bg-[#EED27E]/15 text-[#F3D785]">
                          {item.badge}
                        </span>
                      </div>
                      <p className="text-[11px] text-white/65 mt-0.5 leading-snug">
                        {item.desc}
                      </p>
                    </div>
                    <span
                      className={`shrink-0 mt-0.5 text-[10px] font-extrabold px-2 py-0.5 rounded-md ${
                        on
                          ? 'bg-[#EED27E] text-[#1A1204]'
                          : 'bg-[#2B2018] text-white/50'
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

        {/* Spider Solitaire Difficulty (Suits) */}
        {gameMode === 'spider' && (
          <div className="space-y-2.5 pb-3 border-b border-[#EED27E]/15">
            <div>
              <div className="text-xs font-bold text-[#F3D785]">Spider Difficulty (Suits)</div>
              <p className="text-[11px] text-white/60 mt-0.5 leading-snug">
                More suits make same-suit K→A sequences harder to build.
              </p>
            </div>
            <div className="grid grid-cols-3 gap-2">
              {(
                [
                  {count: 1, title: '1 Suit', note: 'Easy · ♠'},
                  {count: 2, title: '2 Suits', note: 'Medium · ♠ ♥'},
                  {count: 4, title: '4 Suits', note: 'Hard · All 4'},
                ] as {count: SpiderSuits; title: string; note: string}[]
              ).map((opt) => {
                const active = spiderSuits === opt.count;
                return (
                  <button
                    key={opt.count}
                    type="button"
                    onClick={() =>
                      commitOverride({spiderSuits: opt.count === 2 ? undefined : opt.count})
                    }
                    className={`p-2.5 rounded-xl border text-center cursor-pointer transition-colors ${
                      active
                        ? 'border-[#EED27E] bg-[#0F3325] text-[#EED27E]'
                        : 'border-[#EED27E]/20 bg-[#1E1510] text-white/85 hover:border-[#EED27E]/45'
                    }`}
                  >
                    <div className="text-xs font-bold">{opt.title}</div>
                    <div className="text-[10px] text-white/65 mt-0.5">{opt.note}</div>
                  </button>
                );
              })}
            </div>
          </div>
        )}

        {/* Per-Game Speed & Timer Overrides (ALL 64 Games) */}
        <div className="space-y-3.5">
          <div>
            <div className="inline-flex items-center gap-1.5 text-xs font-bold text-[#F3D785]">
              <SlidersHorizontal className="w-3.5 h-3.5" />
              <span>Speed &amp; Timer Override</span>
            </div>
            <p className="text-[11px] text-white/60 mt-0.5 leading-snug">
              Leave on Global to follow Club Settings, or customize just for {gameTitle}.
            </p>
          </div>

          {/* Bot Speed */}
          <div className="space-y-1.5">
            <div className="text-xs font-semibold text-white/85">
              Bot Speed <span className="text-white/50 font-normal">(Global: {globalSpeedLabel})</span>
            </div>
            <div className="grid grid-cols-4 gap-1.5">
              <button
                type="button"
                onClick={() => commitOverride({tableSpeed: undefined})}
                className={`py-2 rounded-lg border text-[11px] font-bold cursor-pointer transition-colors ${
                  currentOverride.tableSpeed === undefined
                    ? 'border-[#EED27E] bg-[#0F3325] text-[#EED27E]'
                    : 'border-[#EED27E]/20 bg-[#1E1510] text-white/80 hover:border-[#EED27E]/45'
                }`}
              >
                Global
              </button>
              {(['relaxed', 'normal', 'fast'] as TableSpeed[]).map((spd) => {
                const active = currentOverride.tableSpeed === spd;
                return (
                  <button
                    key={spd}
                    type="button"
                    onClick={() => commitOverride({tableSpeed: spd})}
                    className={`py-2 rounded-lg border text-[11px] font-bold capitalize cursor-pointer transition-colors ${
                      active
                        ? 'border-[#EED27E] bg-[#0F3325] text-[#EED27E]'
                        : 'border-[#EED27E]/20 bg-[#1E1510] text-white/80 hover:border-[#EED27E]/45'
                    }`}
                  >
                    {spd}
                  </button>
                );
              })}
            </div>
          </div>

          {/* Action & Penalty Pause */}
          <div className="space-y-1.5">
            <div className="text-xs font-semibold text-white/85">
              Action &amp; Penalty Pause{' '}
              <span className="text-white/50 font-normal">(Global: {globalPauseLabel})</span>
            </div>
            <div className="grid grid-cols-3 gap-1.5">
              {(
                [
                  {val: undefined, label: 'Global'},
                  {val: true, label: 'On'},
                  {val: false, label: 'Off'},
                ] as {val: boolean | undefined; label: string}[]
              ).map((opt) => {
                const active = currentOverride.pauseOnAction === opt.val;
                return (
                  <button
                    key={opt.label}
                    type="button"
                    onClick={() => commitOverride({pauseOnAction: opt.val})}
                    className={`py-2 rounded-lg border text-[11px] font-bold cursor-pointer transition-colors ${
                      active
                        ? 'border-[#EED27E] bg-[#0F3325] text-[#EED27E]'
                        : 'border-[#EED27E]/20 bg-[#1E1510] text-white/80 hover:border-[#EED27E]/45'
                    }`}
                  >
                    {opt.label}
                  </button>
                );
              })}
            </div>
          </div>

          {/* Turn Timer */}
          <div className="space-y-1.5">
            <div className="inline-flex items-center gap-1.5 text-xs font-semibold text-white/85">
              <Clock className="w-3.5 h-3.5 text-[#EED27E]" />
              <span>
                Turn Timer{' '}
                <span className="text-white/50 font-normal">(Global: {globalTimerLabel})</span>
              </span>
            </div>
            <div className="grid grid-cols-3 gap-1.5">
              <button
                type="button"
                onClick={() =>
                  commitOverride({turnTimerEnabled: undefined, turnTimerSeconds: undefined})
                }
                className={`py-2 rounded-lg border text-[11px] font-bold cursor-pointer transition-colors ${
                  currentOverride.turnTimerEnabled === undefined
                    ? 'border-[#EED27E] bg-[#0F3325] text-[#EED27E]'
                    : 'border-[#EED27E]/20 bg-[#1E1510] text-white/80 hover:border-[#EED27E]/45'
                }`}
              >
                Global
              </button>
              <button
                type="button"
                onClick={() =>
                  commitOverride({turnTimerEnabled: true, turnTimerSeconds: effectiveTimerSec})
                }
                className={`py-2 rounded-lg border text-[11px] font-bold cursor-pointer transition-colors ${
                  currentOverride.turnTimerEnabled === true
                    ? 'border-[#EED27E] bg-[#0F3325] text-[#EED27E]'
                    : 'border-[#EED27E]/20 bg-[#1E1510] text-white/80 hover:border-[#EED27E]/45'
                }`}
              >
                On
              </button>
              <button
                type="button"
                onClick={() =>
                  commitOverride({turnTimerEnabled: false, turnTimerSeconds: undefined})
                }
                className={`py-2 rounded-lg border text-[11px] font-bold cursor-pointer transition-colors ${
                  currentOverride.turnTimerEnabled === false
                    ? 'border-[#EED27E] bg-[#0F3325] text-[#EED27E]'
                    : 'border-[#EED27E]/20 bg-[#1E1510] text-white/80 hover:border-[#EED27E]/45'
                }`}
              >
                Off
              </button>
            </div>

            {effectiveTimerOn && currentOverride.turnTimerEnabled !== false && (
              <div className="grid grid-cols-4 gap-1.5 pt-1">
                {([10, 15, 20, 30] as TurnTimerDuration[]).map((sec) => {
                  const selected =
                    effectiveTimerSec === sec &&
                    (currentOverride.turnTimerSeconds !== undefined ||
                      currentOverride.turnTimerEnabled === undefined);
                  return (
                    <button
                      key={sec}
                      type="button"
                      onClick={() =>
                        commitOverride({turnTimerEnabled: true, turnTimerSeconds: sec})
                      }
                      className={`py-2 rounded-lg border text-xs font-bold tabular-nums cursor-pointer transition-colors ${
                        selected
                          ? 'border-[#EED27E] bg-[#EED27E] text-[#1A1204]'
                          : 'border-[#EED27E]/20 bg-[#1E1510] text-white hover:border-[#EED27E]/45'
                      }`}
                    >
                      {sec}s
                    </button>
                  );
                })}
              </div>
            )}
          </div>
        </div>

        {/* Footer */}
        <div className="flex items-center justify-between gap-3 pt-2 border-t border-[#EED27E]/15">
          <button
            type="button"
            onClick={resetGameToGlobal}
            disabled={!hasAnyActive}
            className={`inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-semibold border transition-colors ${
              hasAnyActive
                ? 'border-[#EED27E]/30 bg-[#1E1510] text-[#EED27E] hover:bg-[#2A1E16] cursor-pointer'
                : 'border-white/5 bg-white/5 text-white/30 cursor-not-allowed'
            }`}
          >
            <RotateCcw className="w-3.5 h-3.5" />
            <span>Reset to Global</span>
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
