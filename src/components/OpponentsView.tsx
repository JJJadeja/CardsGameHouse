import {ArrowLeft, Check, Play} from 'lucide-react';
import {useState} from 'react';
import type {AIDifficulty, OpponentId} from '../types/game';
import {AnimatedToonCharacter, TOON_MOOD_META, type ToonMood} from './AnimatedToonCharacter';
import {AnimatedOpponentAvatar, TOON_OPPONENTS} from './OpponentAvatars';

interface OpponentsViewProps {
  selectedOpponent: OpponentId;
  selectedDifficulty: AIDifficulty;
  onSelectOpponent: (id: OpponentId, difficulty: AIDifficulty) => void;
  onStartMatch: () => void;
  onBackToLobby?: () => void;
}

const MOOD_LIST: ToonMood[] = ['idle', 'happy', 'think', 'shock'];

export function OpponentsView({
  selectedOpponent,
  selectedDifficulty,
  onSelectOpponent,
  onStartMatch,
  onBackToLobby,
}: OpponentsViewProps) {
  const [previewMood, setPreviewMood] = useState<ToonMood>('idle');

  return (
    <div className="max-w-3xl mx-auto px-4 sm:px-6 py-6 space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-start gap-3">
          {onBackToLobby && (
            <button
              type="button"
              onClick={onBackToLobby}
              aria-label="Back to Lobby"
              className="mt-0.5 px-3 py-2 rounded-xl bg-white/10 hover:bg-white/20 border border-white/15 text-white text-xs font-bold inline-flex items-center gap-1.5 shrink-0 cursor-pointer"
            >
              <ArrowLeft className="w-3.5 h-3.5" />
              Lobby
            </button>
          )}
          <div>
            <h1 className="font-display text-2xl font-bold text-white">Toon Characters &amp; Rivals</h1>
            <p className="text-xs text-emerald-100/70 mt-0.5">
              Preview your animated 2D player expressions and select your clubhouse opponent.
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={onStartMatch}
          className="px-4 py-2.5 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold inline-flex items-center gap-1.5 shadow-md cursor-pointer"
        >
          <Play className="w-3.5 h-3.5 fill-current" />
          Play Now
        </button>
      </div>

      {/* User's Custom 2D Toon Character Expression Showcase */}
      <section className="wood-desk-frame p-2 rounded-[24px]">
        <div className="rounded-[18px] wood-desk-inlay felt-glow-surface bg-[#0A2C20] p-5 flex flex-col sm:flex-row items-center gap-6">
          <div className="pt-5 pb-1 shrink-0">
            <AnimatedToonCharacter
              mood={previewMood}
              size="xl"
              nameplate="Clubhouse Hero"
              activeTurn={previewMood === 'think'}
              speechBubble={TOON_MOOD_META[previewMood].defaultBanter}
            />
          </div>

          <div className="flex-1 min-w-0 space-y-3 text-center sm:text-left">
            <div>
              <h2 className="font-display text-lg font-bold text-white">Your 2D Toon Character</h2>
              <p className="text-xs text-emerald-100/75 mt-0.5">
                Reacts automatically at the card table on turns, big wins, and surprises. Tap an expression to test it live.
              </p>
            </div>

            <div className="flex flex-wrap items-center justify-center sm:justify-start gap-2">
              {MOOD_LIST.map((mood) => {
                const active = previewMood === mood;
                return (
                  <button
                    key={mood}
                    type="button"
                    onClick={() => setPreviewMood(mood)}
                    className={`px-3.5 py-2 rounded-xl text-xs font-semibold transition-all cursor-pointer border ${
                      active
                        ? 'bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] border-[#FFF2BE]/70 shadow-md'
                        : 'bg-black/30 text-emerald-100 border-[#C9A44C]/35 hover:border-[#E7C66C]/70'
                    }`}
                  >
                    {TOON_MOOD_META[mood].label}
                  </button>
                );
              })}
            </div>
          </div>
        </div>
      </section>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        {TOON_OPPONENTS.map((opp, idx) => {
          const active = selectedOpponent === opp.id;
          return (
            <button
              key={opp.id}
              type="button"
              onClick={() => onSelectOpponent(opp.id, opp.difficulty)}
              className={`text-left p-5 rounded-2xl border transition-all cursor-pointer flex items-start gap-4 ${
                active
                  ? 'bg-[#10382B] border-[#E7C66C] ring-1 ring-[#E7C66C]/60 shadow-lg'
                  : 'bg-[#0D2E23] border-[#C9A44C]/30 hover:border-[#E7C66C]/70'
              }`}
            >
              <div className="shrink-0 flex items-end justify-center">
                <AnimatedOpponentAvatar
                  id={opp.id}
                  isActiveTurn={active}
                  mood={active ? 'happy' : 'idle'}
                  index={idx}
                  className="w-20 h-20 drop-shadow-[0_8px_12px_rgba(0,0,0,0.6)]"
                />
              </div>

              <div className="flex-1 min-w-0 space-y-1.5">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-display text-lg font-bold text-white">{opp.name}</span>
                  {active && (
                    <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-[#EED27E]">
                      <Check className="w-3.5 h-3.5" />
                      Active
                    </span>
                  )}
                </div>
                <div className="text-xs text-emerald-200/80">
                  {opp.role} · {opp.difficulty.charAt(0).toUpperCase() + opp.difficulty.slice(1)} AI
                </div>
                <p className="text-xs text-slate-300/85 leading-relaxed">{opp.styleNote}</p>
              </div>
            </button>
          );
        })}
      </div>

      <div className="bg-[#0D2E23] border border-[#C9A44C]/35 rounded-2xl p-4 flex flex-wrap items-center justify-between gap-3">
        <span className="text-xs text-emerald-100/85">
          Current Difficulty Calibration:{' '}
          <strong className="text-[#EED27E] capitalize">{selectedDifficulty}</strong>
        </span>
        <div className="inline-flex p-1 bg-black/30 rounded-xl border border-[#C9A44C]/30">
          {(['casual', 'tactical', 'grandmaster'] as AIDifficulty[]).map((d) => (
            <button
              key={d}
              type="button"
              onClick={() => onSelectOpponent(selectedOpponent, d)}
              className={`px-3 py-1 text-xs font-semibold rounded-lg capitalize cursor-pointer ${
                selectedDifficulty === d ? 'bg-[#E7C66C] text-[#1A1306]' : 'text-white/80'
              }`}
            >
              {d}
            </button>
          ))}
        </div>
      </div>
    </div>
  );
}
