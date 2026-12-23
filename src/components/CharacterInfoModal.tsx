import {AnimatePresence, motion} from 'motion/react';
import {Check, Play, Star, X} from 'lucide-react';
import {useEffect, useState} from 'react';
import {
  CHARACTER_INFO_PROFILES,
  MIN_CALIBRATION_MATCHES,
  computeLiveSkills,
  normalizeCharacterStats,
} from '../data/characterProfiles';
import type {CharacterId, GameMode, PlayerProfile} from '../types/game';
import {AnimatedToonCharacter} from './AnimatedToonCharacter';

interface CharacterInfoModalProps {
  characterId: CharacterId | null;
  profile: PlayerProfile;
  onSelectCharacter: (id: CharacterId) => void;
  onLaunchGame?: (mode: GameMode) => void;
  onClose: () => void;
}

export function CharacterInfoModal({
  characterId,
  profile,
  onSelectCharacter,
  onLaunchGame,
  onClose,
}: CharacterInfoModalProps) {
  const info = characterId ? CHARACTER_INFO_PROFILES[characterId] : null;
  const isSelected = characterId !== null && profile.selectedCharacter === characterId;
  const stats = normalizeCharacterStats(
    characterId ? profile.characterStats?.[characterId] : undefined,
  );
  const liveSkills = computeLiveSkills(stats);
  const hasBaseSkills = Boolean(info && info.skills.length > 0);
  const [skillTab, setSkillTab] = useState<'base' | 'live'>(hasBaseSkills ? 'base' : 'live');

  useEffect(() => {
    setSkillTab(hasBaseSkills ? 'base' : 'live');
  }, [characterId, hasBaseSkills]);

  const activeSkills =
    skillTab === 'base' && hasBaseSkills
      ? (info?.skills ?? []).map((s) => ({
          label: s.label,
          percent: s.percent as number | null,
          detail: '',
        }))
      : liveSkills;

  const isCalibrating = skillTab === 'live' && stats.played < MIN_CALIBRATION_MATCHES;

  return (
    <AnimatePresence>
      {info && characterId && (
        <motion.div
          key="char-info-backdrop"
          initial={{opacity: 0}}
          animate={{opacity: 1}}
          exit={{opacity: 0}}
          onClick={onClose}
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4"
        >
          <motion.div
            key={characterId}
            initial={{opacity: 0, scale: 0.92, y: 16}}
            animate={{opacity: 1, scale: 1, y: 0}}
            exit={{opacity: 0, scale: 0.94, y: 12}}
            transition={{duration: 0.2, ease: [0.16, 1, 0.3, 1]}}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md max-h-[90vh] overflow-y-auto rounded-3xl border border-[#EED27E]/65 bg-gradient-to-b from-[#103828] to-[#081C14] shadow-[0_24px_60px_rgba(0,0,0,0.65)] p-5 space-y-4 text-white"
          >
            {/* Header: Nickname Badge + Close */}
            <div className="flex items-center justify-between gap-2">
              <div
                style={{
                  borderColor: `${info.accentColor}99`,
                  backgroundColor: `${info.accentColor}22`,
                }}
                className="inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-[11px] font-bold text-[#EED27E]"
              >
                <Star className="w-3 h-3 fill-[#EED27E] text-[#EED27E]" />
                <span>{info.nickname}</span>
              </div>
              <button
                type="button"
                onClick={onClose}
                aria-label="Close character card"
                className="w-8 h-8 rounded-full bg-white/10 hover:bg-white/20 flex items-center justify-center transition-colors cursor-pointer"
              >
                <X className="w-4 h-4 text-white" />
              </button>
            </div>

            {/* Hero: Live Blinking Rig + Name + Style + Lucky Card */}
            <div className="flex items-center gap-4">
              <div
                style={{
                  background: `radial-gradient(circle at 50% 45%, ${info.accentColor}44, #071B13 78%)`,
                }}
                className="w-28 h-28 shrink-0 rounded-2xl border border-white/10 flex items-end justify-center overflow-hidden pt-2"
              >
                <AnimatedToonCharacter
                  characterId={characterId}
                  mood="idle"
                  activeTurn={isSelected}
                  size="md"
                />
              </div>
              <div className="min-w-0 flex-1 space-y-1.5">
                <h2 className="text-2xl font-display font-extrabold leading-tight text-white">
                  {info.name}
                </h2>
                <p className="text-xs font-semibold text-[#EED27E]">{info.role}</p>
                <span className="inline-block rounded-lg border border-white/15 bg-white/5 px-2.5 py-1 text-[11px] font-medium text-[#D8EFE4]">
                  {info.playStyle}
                </span>
                <div className="flex items-center gap-2 pt-0.5">
                  <div className="w-8 h-10 rounded-md bg-[#FCF7EC] border border-[#D5C4A1] shadow flex flex-col items-center justify-center leading-none">
                    <span
                      className={`text-sm font-black ${
                        info.luckyCard.isRed ? 'text-red-600' : 'text-slate-900'
                      }`}
                    >
                      {info.luckyCard.rank}
                    </span>
                    <span
                      className={`text-xs ${
                        info.luckyCard.isRed ? 'text-red-600' : 'text-slate-900'
                      }`}
                    >
                      {info.luckyCard.suit}
                    </span>
                  </div>
                  <div className="min-w-0">
                    <div className="text-[9px] font-bold tracking-wider uppercase text-[#EED27E]/85">
                      Lucky Card
                    </div>
                    <div className="text-xs font-semibold text-white truncate">
                      {info.luckyCard.label}
                    </div>
                  </div>
                </div>
              </div>
            </div>

            {/* Signature Trait */}
            <div className="rounded-xl border border-[#EED27E]/30 bg-black/30 px-3.5 py-2.5 space-y-0.5">
              <div className="text-[9px] font-bold tracking-widest uppercase text-[#EED27E]">
                Signature
              </div>
              <div className="text-xs sm:text-sm font-medium text-white">
                {info.signatureTrait}
              </div>
            </div>

            {/* Skills with Base | Live Toggle */}
            <div className="space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <div className="text-[10px] font-bold tracking-widest uppercase text-[#EED27E]">
                  Skills
                </div>
                <div className="inline-flex rounded-lg border border-white/15 bg-black/35 p-0.5">
                  {hasBaseSkills && (
                    <button
                      type="button"
                      onClick={() => setSkillTab('base')}
                      className={`px-2.5 py-1 rounded-md text-[10.5px] font-bold transition-colors cursor-pointer ${
                        skillTab === 'base'
                          ? 'bg-[#EED27E] text-[#1A1204]'
                          : 'text-[#B3D5C5] hover:text-white'
                      }`}
                    >
                      Base
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => setSkillTab('live')}
                    className={`px-2.5 py-1 rounded-md text-[10.5px] font-bold transition-colors cursor-pointer ${
                      skillTab === 'live'
                        ? 'bg-emerald-400 text-[#062419]'
                        : 'text-[#B3D5C5] hover:text-white'
                    }`}
                  >
                    Live
                  </button>
                </div>
              </div>

              {isCalibrating && (
                <div className="rounded-lg border border-[#EED27E]/35 bg-[#EED27E]/10 px-2.5 py-1.5 text-[10.5px] font-medium text-[#F5E19E]">
                  Calibrating · {stats.played}/{MIN_CALIBRATION_MATCHES} player matches logged as {info.name}
                </div>
              )}

              <div className="space-y-2">
                {activeSkills.map((skill) => {
                  const pct = skill.percent;
                  const barClass =
                    pct === null
                      ? 'from-white/10 to-white/10'
                      : pct >= 90
                        ? 'from-emerald-400 to-[#EED27E]'
                        : pct >= 60
                          ? 'from-emerald-500 to-emerald-300'
                          : 'from-amber-500 to-amber-200';
                  return (
                    <div key={`${skillTab}-${skill.label}`} className="space-y-1">
                      <div className="flex items-center justify-between text-xs gap-2">
                        <div className="flex items-center gap-2 min-w-0">
                          <span className="font-semibold text-[#E5F4EC]">{skill.label}</span>
                          {skill.detail && (
                            <span className="text-[10px] text-[#9CC6B2] truncate">{skill.detail}</span>
                          )}
                        </div>
                        <span className="font-bold text-[#EED27E] tabular-nums shrink-0">
                          {pct === null ? '—' : `${pct}%`}
                        </span>
                      </div>
                      <div className="h-2 w-full rounded-full bg-white/10 overflow-hidden">
                        <motion.div
                          initial={{width: 0}}
                          animate={{width: `${pct === null ? 0 : Math.min(100, Math.max(0, pct))}%`}}
                          transition={{duration: 0.45, ease: [0.16, 1, 0.3, 1]}}
                          className={`h-full rounded-full bg-gradient-to-r ${barClass}`}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
              <p className="text-[10px] text-[#9CC6B2]">
                {skillTab === 'base'
                  ? 'Character base rating · Switch to Live for your real stats.'
                  : `Calculated only when you play as ${info.name} — bot games never count.`}
              </p>
            </div>

            {/* Favorite Games */}
            {info.favoriteGames.length > 0 && (
              <div className="space-y-2">
                <div className="text-[10px] font-bold tracking-widest uppercase text-[#EED27E]">
                  Favorite Games · Tap to Play
                </div>
                <div className="flex flex-wrap gap-2">
                  {info.favoriteGames.map((fav) => (
                    <button
                      key={fav.mode}
                      type="button"
                      onClick={() => {
                        onLaunchGame?.(fav.mode);
                        onClose();
                      }}
                      className="inline-flex items-center gap-1 rounded-xl border border-[#EED27E]/45 bg-[#154532] hover:bg-[#1C5A41] px-3 py-1.5 text-xs font-bold text-white transition-colors cursor-pointer"
                    >
                      <Play className="w-3 h-3 fill-[#EED27E] text-[#EED27E]" />
                      <span>{fav.label}</span>
                    </button>
                  ))}
                </div>
                {!isSelected && (
                  <p className="text-[10.5px] text-[#B3D5C5]">
                    {info.name} joins as your opponent in multiplayer favorite games.
                  </p>
                )}
              </div>
            )}

            {/* Play Records */}
            <div className="space-y-1.5">
              <div className="flex items-center justify-between">
                <div className="text-[10px] font-bold tracking-widest uppercase text-[#EED27E]">
                  Play Records
                </div>
                {stats.avgTurnSeconds !== null && (
                  <span className="text-[10px] font-semibold text-[#9CC6B2] tabular-nums">
                    Avg {stats.avgTurnSeconds.toFixed(1)}s / move
                  </span>
                )}
              </div>
              <div className="grid grid-cols-3 gap-2">
                <div className="rounded-xl border border-white/10 bg-white/5 py-2 text-center">
                  <div className="text-base font-extrabold text-white tabular-nums">{stats.played}</div>
                  <div className="text-[10px] text-[#B3D5C5]">Played</div>
                </div>
                <div className="rounded-xl border border-white/10 bg-white/5 py-2 text-center">
                  <div className="text-base font-extrabold text-emerald-300 tabular-nums">{stats.wins}</div>
                  <div className="text-[10px] text-[#B3D5C5]">Wins</div>
                </div>
                <div className="rounded-xl border border-white/10 bg-white/5 py-2 text-center">
                  <div className="text-base font-extrabold text-rose-300 tabular-nums">{stats.losses}</div>
                  <div className="text-[10px] text-[#B3D5C5]">Losses</div>
                </div>
                <div className="rounded-xl border border-white/10 bg-white/5 py-2 text-center">
                  <div className="text-base font-extrabold text-amber-200 tabular-nums">{stats.draws}</div>
                  <div className="text-[10px] text-[#B3D5C5]">Draws</div>
                </div>
                <div className="rounded-xl border border-white/10 bg-white/5 py-2 text-center">
                  <div className="text-base font-extrabold text-white tabular-nums">{stats.winRate}%</div>
                  <div className="text-[10px] text-[#B3D5C5]">Win %</div>
                </div>
                <div className="rounded-xl border border-white/10 bg-white/5 py-2 text-center">
                  <div className="text-base font-extrabold text-[#EED27E] tabular-nums">{stats.bestStreak}</div>
                  <div className="text-[10px] text-[#B3D5C5]">Best Streak</div>
                </div>
              </div>
            </div>

            {/* Select Button */}
            <button
              type="button"
              onClick={() => {
                onSelectCharacter(characterId);
                onClose();
              }}
              className={`w-full h-11 rounded-xl font-bold text-sm flex items-center justify-center gap-2 transition-colors cursor-pointer ${
                isSelected
                  ? 'bg-[#1E5740] text-white border border-emerald-400/40'
                  : 'bg-[#EED27E] hover:bg-[#F5DF9A] text-[#1A1204]'
              }`}
            >
              {isSelected ? (
                <>
                  <Check className="w-4 h-4" />
                  <span>Selected as Your Character</span>
                </>
              ) : (
                <span>Play as {info.name}</span>
              )}
            </button>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
