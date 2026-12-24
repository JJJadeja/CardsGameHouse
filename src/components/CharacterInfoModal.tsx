import {AnimatePresence, motion} from 'motion/react';
import {Check, Play, RotateCw, X} from 'lucide-react';
import {useEffect, useState} from 'react';
import royalCardByte from '../assets/images/royal_card_byte_1798047823137.jpg';
import royalCardExmen from '../assets/images/royal_card_exmen_1798047821768.jpg';
import royalCardJesal from '../assets/images/royal_card_jesal_1798117599625.jpg';
import royalCardJj from '../assets/images/royal_card_jj_1798047821757.jpg';
import royalCardKano from '../assets/images/royal_card_kano_1798047829235.jpg';
import royalCardMunnabhai from '../assets/images/royal_card_munnabhai_1798047821039.jpg';
import royalCardVm from '../assets/images/royal_card_vm_1798047820352.jpg';
import {
  CHARACTER_INFO_PROFILES,
  MIN_CALIBRATION_MATCHES,
  computeLiveSkills,
  normalizeCharacterStats,
} from '../data/characterProfiles';
import type {CharacterId, GameMode, PlayerProfile} from '../types/game';
import {CharacterPuppetRig, type RigCharacterId} from './AnimatedToonCharacter';

const ROYAL_CARD_ART: Record<CharacterId, string> = {
  card_kid: royalCardJj,
  fouji: royalCardExmen,
  kano: royalCardKano,
  vm: royalCardVm,
  munnabhai: royalCardMunnabhai,
  jesal: royalCardJesal,
  byte: royalCardByte,
};

/** Fine-tunes portrait placement inside each generated ornate gold arch. */
const ARCH_PORTRAIT_CLASS: Record<CharacterId, string> = {
  card_kid: 'w-44 h-48 sm:w-48 sm:h-52 -translate-y-1',
  fouji: 'w-40 h-44 sm:w-44 sm:h-48 -translate-y-2',
  kano: 'w-44 h-48 sm:w-48 sm:h-52 -translate-y-1',
  vm: 'w-40 h-44 sm:w-44 sm:h-48 -translate-y-2',
  munnabhai: 'w-42 h-46 sm:w-46 sm:h-50 -translate-y-1',
  jesal: 'w-42 h-46 sm:w-46 sm:h-50 -translate-y-1',
  byte: 'w-44 h-48 sm:w-48 sm:h-52 translate-y-1',
};

const LIGHT_ARCH_IDS: ReadonlySet<CharacterId> = new Set<CharacterId>([
  'vm',
  'munnabhai',
  'jesal',
  'fouji',
]);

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
  const [flipped, setFlipped] = useState(false);

  useEffect(() => {
    setSkillTab(hasBaseSkills ? 'base' : 'live');
    setFlipped(false);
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
  const cardArt = characterId ? ROYAL_CARD_ART[characterId] : royalCardJj;
  const isLightArch = characterId ? LIGHT_ARCH_IDS.has(characterId) : false;

  const topBaseRating =
    info && info.skills.length > 0
      ? Math.round(info.skills.reduce((sum, s) => sum + s.percent, 0) / info.skills.length)
      : null;

  return (
    <AnimatePresence>
      {info && characterId && (
        <motion.div
          key="char-info-backdrop"
          initial={{opacity: 0}}
          animate={{opacity: 1}}
          exit={{opacity: 0}}
          transition={{duration: 0.18}}
          onClick={onClose}
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 backdrop-blur-sm p-3 sm:p-5"
        >
          {/* Perspective container for 3D collector card flip */}
          <motion.div
            key={characterId}
            initial={{opacity: 0, scale: 0.9, y: 18}}
            animate={{opacity: 1, scale: 1, y: 0}}
            exit={{opacity: 0, scale: 0.94, y: 14}}
            transition={{duration: 0.24, ease: [0.16, 1, 0.3, 1]}}
            onClick={(e) => e.stopPropagation()}
            style={{perspective: '1400px'}}
            className="w-full max-w-[390px] sm:max-w-[408px]"
          >
            <motion.div
              animate={{rotateY: flipped ? 180 : 0}}
              transition={{duration: 0.55, ease: [0.22, 1, 0.36, 1]}}
              style={{transformStyle: 'preserve-3d'}}
              className="relative w-full min-h-[550px] sm:min-h-[580px]"
            >
              {/* ================= FRONT FACE: ROYAL COLLECTOR PORTRAIT CARD ================= */}
              <div
                style={{backfaceVisibility: 'hidden', WebkitBackfaceVisibility: 'hidden'}}
                className={`relative w-full h-[550px] sm:h-[580px] rounded-[26px] overflow-hidden border-[2.5px] border-[#EED27E] shadow-[0_28px_70px_rgba(0,0,0,0.78),0_0_0_1px_rgba(255,244,200,0.35)_inset] bg-[#081C14] ${
                  flipped ? 'pointer-events-none' : ''
                }`}
              >
                {/* Full-bleed ornate gold filigree playing-card background */}
                <img
                  src={cardArt}
                  alt=""
                  aria-hidden="true"
                  draggable={false}
                  referrerPolicy="no-referrer"
                  className="pointer-events-none absolute inset-0 w-full h-full object-cover object-center select-none"
                />

                {/* Subtle inner gold foil double-frame */}
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-[6px] rounded-[20px] border border-[#FFF2BE]/45"
                />

                {/* Soft diagonal royal gold sheen sweep */}
                <motion.div
                  aria-hidden="true"
                  animate={{x: ['-140%', '220%']}}
                  transition={{
                    duration: 1.9,
                    repeat: Infinity,
                    repeatDelay: 4.6,
                    ease: 'easeInOut',
                  }}
                  className="pointer-events-none absolute inset-y-0 -left-1/2 w-1/2 skew-x-[-20deg] bg-gradient-to-r from-transparent via-[#FFF6CE]/18 to-transparent"
                />

                {/* Top Corner Index (Lucky Card Rank + Suit) & Close Button */}
                <div className="relative z-20 flex items-start justify-between p-4">
                  <div
                    className="w-11 rounded-xl border border-[#C9A44C]/90 bg-[#FCF7EC] py-1.5 shadow-[0_6px_14px_rgba(0,0,0,0.55)] flex flex-col items-center justify-center leading-none select-none"
                    title={`Lucky Card: ${info.luckyCard.label}`}
                  >
                    <span
                      className={`font-display text-lg font-black tracking-tight ${
                        info.luckyCard.isRed ? 'text-[#C81E1E]' : 'text-[#111827]'
                      }`}
                    >
                      {info.luckyCard.rank}
                    </span>
                    <span
                      className={`text-sm mt-0.5 ${
                        info.luckyCard.isRed ? 'text-[#C81E1E]' : 'text-[#111827]'
                      }`}
                    >
                      {info.luckyCard.suit}
                    </span>
                  </div>

                  <button
                    type="button"
                    onClick={onClose}
                    aria-label="Close character card"
                    className="w-9 h-9 rounded-full border border-[#EED27E]/65 bg-[#091F16]/85 hover:bg-[#133B2A] flex items-center justify-center shadow-[0_4px_12px_rgba(0,0,0,0.5)] transition-colors cursor-pointer"
                  >
                    <X className="w-4 h-4 text-[#F8E7AE]" />
                  </button>
                </div>

                {/* Live Animated Character Rig Centered Inside the Ornate Arch */}
                <div className="pointer-events-none absolute inset-x-0 top-[76px] bottom-[210px] z-10 flex items-end justify-center">
                  {/* Subtle halo behind character for crisp depth */}
                  <div
                    aria-hidden="true"
                    style={{
                      background: isLightArch
                        ? 'radial-gradient(circle at 50% 62%, rgba(25,18,6,0.16) 0%, transparent 66%)'
                        : `radial-gradient(circle at 50% 56%, ${info.accentColor}40 0%, transparent 68%)`,
                    }}
                    className="absolute w-52 h-52 rounded-full"
                  />
                  <div className={`relative ${ARCH_PORTRAIT_CLASS[characterId]} drop-shadow-[0_14px_22px_rgba(0,0,0,0.65)]`}>
                    <CharacterPuppetRig
                      id={characterId as RigCharacterId}
                      activeTurn={isSelected}
                      mood="idle"
                    />
                  </div>
                </div>

                {/* Bottom Royal Velvet Scrim & Engraved Typography Plate */}
                <div className="absolute inset-x-0 bottom-0 z-20 bg-gradient-to-t from-[#05140E] via-[#071D14]/96 to-transparent pt-16 pb-4 px-5 flex flex-col justify-end">
                  <div className="text-center space-y-1">
                    {/* Quiet unboxed kicker */}
                    <div className="flex items-center justify-center gap-1.5 text-[10.5px] font-semibold tracking-[0.14em] uppercase text-[#EED27E]">
                      <span className="truncate">{info.nickname}</span>
                      <span aria-hidden="true" className="text-[#EED27E]/60">·</span>
                      <span className="truncate text-[#D7EDE3]">{info.role}</span>
                    </div>

                    <h2 className="font-display text-[32px] leading-[1.05] font-extrabold tracking-wide text-[#FFF7DF] drop-shadow-[0_2px_6px_rgba(0,0,0,0.65)]">
                      {info.name}
                    </h2>

                    <p className="text-xs font-medium text-[#CFE7DC]/90">{info.playStyle}</p>
                  </div>

                  {/* Antique Gold Hairline Rule & Signature Quote */}
                  <div className="my-2.5 flex items-center gap-2">
                    <span className="h-px flex-1 bg-gradient-to-r from-transparent to-[#EED27E]/65" />
                    <span aria-hidden="true" className="text-[10px] text-[#EED27E]">◆</span>
                    <span className="h-px flex-1 bg-gradient-to-l from-transparent to-[#EED27E]/65" />
                  </div>

                  <p className="text-center text-xs leading-snug text-[#F5E9C6] italic px-2 min-h-[30px] flex items-center justify-center">
                    “{info.signatureTrait}”
                  </p>

                  {/* Clean Unboxed Collector Summary Line (Tabular Numerals) */}
                  <div className="mt-2.5 mb-3.5 flex items-center justify-between text-[11px] font-semibold text-[#D6EDE2] border-y border-[#EED27E]/25 py-1.5 px-1 tabular-nums">
                    <span>
                      Lucky <strong className="text-[#FFF3C4]">{info.luckyCard.rank}{info.luckyCard.suit}</strong>
                    </span>
                    <span aria-hidden="true" className="text-[#EED27E]/45">·</span>
                    <span>
                      {topBaseRating !== null ? (
                        <>Rating <strong className="text-[#FFF3C4]">{topBaseRating}%</strong></>
                      ) : (
                        <>Win Rate <strong className="text-[#FFF3C4]">{stats.winRate}%</strong></>
                      )}
                    </span>
                    <span aria-hidden="true" className="text-[#EED27E]/45">·</span>
                    <span>
                      Played <strong className="text-[#FFF3C4]">{stats.played}</strong>
                    </span>
                  </div>

                  {/* Bottom Royal Action Row */}
                  <div className="flex items-center gap-2.5">
                    <button
                      type="button"
                      onClick={() => setFlipped(true)}
                      className="h-11 px-4 rounded-xl border border-[#EED27E]/65 bg-[#0C2F21]/90 hover:bg-[#144733] text-[#F6DF96] text-xs font-bold inline-flex items-center justify-center gap-1.5 whitespace-nowrap shrink-0 transition-colors cursor-pointer"
                    >
                      <RotateCw className="w-3.5 h-3.5" />
                      <span>Stats &amp; Games</span>
                    </button>

                    <button
                      type="button"
                      onClick={() => {
                        onSelectCharacter(characterId);
                        onClose();
                      }}
                      className={`h-11 flex-1 rounded-xl font-bold text-sm flex items-center justify-center gap-1.5 whitespace-nowrap transition-colors cursor-pointer shadow-[0_6px_16px_rgba(0,0,0,0.45)] ${
                        isSelected
                          ? 'bg-[#1D5941] text-[#FFF8DF] border border-emerald-300/50'
                          : 'bg-gradient-to-b from-[#F4DF94] via-[#E3BF5E] to-[#B88D2D] hover:brightness-105 text-[#1A1204] border border-[#FFF4C9]/80'
                      }`}
                    >
                      {isSelected ? (
                        <>
                          <Check className="w-4 h-4" />
                          <span>Selected</span>
                        </>
                      ) : (
                        <span>Play as {info.name}</span>
                      )}
                    </button>
                  </div>
                </div>
              </div>

              {/* ================= BACK FACE: ROYAL DOSSIER (SKILLS, GAMES & RECORDS) ================= */}
              <div
                style={{
                  backfaceVisibility: 'hidden',
                  WebkitBackfaceVisibility: 'hidden',
                  transform: 'rotateY(180deg)',
                }}
                className={`absolute inset-0 w-full h-[550px] sm:h-[580px] rounded-[26px] overflow-hidden border-[2.5px] border-[#EED27E] shadow-[0_28px_70px_rgba(0,0,0,0.78),0_0_0_1px_rgba(255,244,200,0.35)_inset] bg-gradient-to-b from-[#0E3325] via-[#092319] to-[#05140E] flex flex-col ${
                  !flipped ? 'pointer-events-none' : ''
                }`}
              >
                {/* Faint watermark edge of the same royal card frame */}
                <img
                  src={cardArt}
                  alt=""
                  aria-hidden="true"
                  draggable={false}
                  referrerPolicy="no-referrer"
                  className="pointer-events-none absolute inset-0 w-full h-full object-cover opacity-[0.14] select-none"
                />
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-[6px] rounded-[20px] border border-[#EED27E]/35"
                />

                {/* Back Header */}
                <div className="relative z-10 flex items-center justify-between gap-2 px-5 pt-4 pb-2.5 border-b border-[#EED27E]/25">
                  <div className="flex items-center gap-2.5 min-w-0">
                    <div className="w-8 h-10 shrink-0 rounded-lg border border-[#C9A44C]/85 bg-[#FCF7EC] flex flex-col items-center justify-center leading-none shadow">
                      <span
                        className={`font-display text-xs font-black ${
                          info.luckyCard.isRed ? 'text-[#C81E1E]' : 'text-[#111827]'
                        }`}
                      >
                        {info.luckyCard.rank}
                      </span>
                      <span
                        className={`text-[10px] ${
                          info.luckyCard.isRed ? 'text-[#C81E1E]' : 'text-[#111827]'
                        }`}
                      >
                        {info.luckyCard.suit}
                      </span>
                    </div>
                    <div className="min-w-0">
                      <h3 className="font-display text-lg font-extrabold text-[#FFF7DF] leading-tight truncate">
                        {info.name}
                      </h3>
                      <p className="text-[11px] font-medium text-[#EED27E] truncate">
                        {info.nickname} · {info.luckyCard.label}
                      </p>
                    </div>
                  </div>

                  <div className="flex items-center gap-1.5 shrink-0">
                    <button
                      type="button"
                      onClick={() => setFlipped(false)}
                      className="h-8 px-2.5 rounded-lg border border-[#EED27E]/50 bg-[#081F16]/85 hover:bg-[#133D2C] text-[11px] font-bold text-[#F4DE95] inline-flex items-center gap-1 whitespace-nowrap cursor-pointer"
                    >
                      <RotateCw className="w-3 h-3" />
                      <span>Portrait</span>
                    </button>
                    <button
                      type="button"
                      onClick={onClose}
                      aria-label="Close character card"
                      className="w-8 h-8 rounded-full border border-[#EED27E]/55 bg-[#081F16]/85 hover:bg-[#133D2C] flex items-center justify-center cursor-pointer"
                    >
                      <X className="w-4 h-4 text-[#F8E7AE]" />
                    </button>
                  </div>
                </div>

                {/* Scrollable Dossier Body */}
                <div className="relative z-10 flex-1 overflow-y-auto px-5 py-3.5 space-y-4">
                  {/* Skills with Base | Live Toggle */}
                  <div className="space-y-2.5">
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-[10.5px] font-display font-bold tracking-[0.14em] uppercase text-[#EED27E]">
                        Royal Ratings
                      </span>
                      <div className="inline-flex rounded-lg border border-[#EED27E]/30 bg-black/40 p-0.5">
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
                              ? 'from-emerald-400 via-[#EED27E] to-[#FFF2BE]'
                              : pct >= 60
                                ? 'from-emerald-500 to-emerald-300'
                                : 'from-amber-600 to-amber-300';
                        return (
                          <div key={`${skillTab}-${skill.label}`} className="space-y-1">
                            <div className="flex items-center justify-between text-xs gap-2">
                              <div className="flex items-center gap-2 min-w-0">
                                <span className="font-semibold text-[#F0F7F3]">{skill.label}</span>
                                {skill.detail && (
                                  <span className="text-[10px] text-[#A2CBB8] truncate">{skill.detail}</span>
                                )}
                              </div>
                              <span className="font-bold text-[#F4DE95] tabular-nums shrink-0">
                                {pct === null ? '—' : `${pct}%`}
                              </span>
                            </div>
                            <div className="h-2 w-full rounded-full bg-black/45 border border-[#EED27E]/15 overflow-hidden">
                              <motion.div
                                initial={{width: 0}}
                                animate={{
                                  width: `${pct === null ? 0 : Math.min(100, Math.max(0, pct))}%`,
                                }}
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
                    <div className="space-y-2 border-t border-[#EED27E]/20 pt-3">
                      <div className="text-[10.5px] font-display font-bold tracking-[0.14em] uppercase text-[#EED27E]">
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
                            className="inline-flex items-center gap-1.5 rounded-xl border border-[#EED27E]/50 bg-[#134230]/90 hover:bg-[#1B5B42] px-3 py-1.5 text-xs font-bold text-[#FFF6DC] transition-colors cursor-pointer"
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
                  <div className="space-y-2 border-t border-[#EED27E]/20 pt-3">
                    <div className="flex items-center justify-between">
                      <span className="text-[10.5px] font-display font-bold tracking-[0.14em] uppercase text-[#EED27E]">
                        Play Records
                      </span>
                      {stats.avgTurnSeconds !== null && (
                        <span className="text-[10px] font-semibold text-[#A2CBB8] tabular-nums">
                          Avg {stats.avgTurnSeconds.toFixed(1)}s / move
                        </span>
                      )}
                    </div>
                    <div className="grid grid-cols-3 gap-2 tabular-nums">
                      <div className="rounded-xl border border-[#EED27E]/22 bg-black/30 py-2 text-center">
                        <div className="text-base font-extrabold text-white">{stats.played}</div>
                        <div className="text-[10px] text-[#B3D5C5]">Played</div>
                      </div>
                      <div className="rounded-xl border border-[#EED27E]/22 bg-black/30 py-2 text-center">
                        <div className="text-base font-extrabold text-emerald-300">{stats.wins}</div>
                        <div className="text-[10px] text-[#B3D5C5]">Wins</div>
                      </div>
                      <div className="rounded-xl border border-[#EED27E]/22 bg-black/30 py-2 text-center">
                        <div className="text-base font-extrabold text-rose-300">{stats.losses}</div>
                        <div className="text-[10px] text-[#B3D5C5]">Losses</div>
                      </div>
                      <div className="rounded-xl border border-[#EED27E]/22 bg-black/30 py-2 text-center">
                        <div className="text-base font-extrabold text-amber-200">{stats.draws}</div>
                        <div className="text-[10px] text-[#B3D5C5]">Draws</div>
                      </div>
                      <div className="rounded-xl border border-[#EED27E]/22 bg-black/30 py-2 text-center">
                        <div className="text-base font-extrabold text-white">{stats.winRate}%</div>
                        <div className="text-[10px] text-[#B3D5C5]">Win %</div>
                      </div>
                      <div className="rounded-xl border border-[#EED27E]/22 bg-black/30 py-2 text-center">
                        <div className="text-base font-extrabold text-[#EED27E]">{stats.bestStreak}</div>
                        <div className="text-[10px] text-[#B3D5C5]">Best Streak</div>
                      </div>
                    </div>
                  </div>
                </div>

                {/* Back Footer Action */}
                <div className="relative z-10 px-5 py-3.5 border-t border-[#EED27E]/20 bg-[#05140E]/90">
                  <button
                    type="button"
                    onClick={() => {
                      onSelectCharacter(characterId);
                      onClose();
                    }}
                    className={`w-full h-11 rounded-xl font-bold text-sm flex items-center justify-center gap-2 transition-colors cursor-pointer shadow-[0_6px_16px_rgba(0,0,0,0.45)] ${
                      isSelected
                        ? 'bg-[#1D5941] text-[#FFF8DF] border border-emerald-300/50'
                        : 'bg-gradient-to-b from-[#F4DF94] via-[#E3BF5E] to-[#B88D2D] hover:brightness-105 text-[#1A1204] border border-[#FFF4C9]/80'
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
                </div>
              </div>
            </motion.div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
