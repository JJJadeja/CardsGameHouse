import {Check, Code2, Download, Edit3, Palette, Trophy} from 'lucide-react';
import {useState} from 'react';
import parlorRoomUrl from '../assets/images/parlor_clubhouse_room_1797092482123.jpg';
import type {ActiveTab, CharacterId, PlayerProfile} from '../types/game';
import {triggerHaptic} from '../utils/feedback';
import {
  AnimatedToonCharacter,
  CardKidPortraitThumb,
  CHARACTER_ROSTER,
  CharacterPuppetRig,
  FoujiPortraitThumb,
  JesalPortraitThumb,
  KanoPortraitThumb,
  MunnabhaiPortraitThumb,
  TOON_MOOD_META,
  VmPortraitThumb,
  type RigCharacterId,
  type ToonMood,
} from './AnimatedToonCharacter';
import {OpponentSvg} from './OpponentAvatars';

import {CharacterInfoModal} from './CharacterInfoModal';
import type {GameMode} from '../types/game';

interface ParlorTableShowcaseProps {
  profile: PlayerProfile;
  hapticsEnabled: boolean;
  lobbyMood: ToonMood;
  showLobbyBubble: boolean;
  onCycleMood: () => void;
  onUpdateProfileName: (name: string) => void;
  onSelectCharacter: (id: CharacterId) => void;
  onLaunchGame?: (mode: GameMode) => void;
  onNavigateTab: (tab: ActiveTab) => void;
  onOpenBackup?: () => void;
}

export function ParlorTableShowcase({
  profile,
  hapticsEnabled,
  lobbyMood,
  showLobbyBubble,
  onCycleMood,
  onUpdateProfileName,
  onSelectCharacter,
  onLaunchGame,
  onNavigateTab,
  onOpenBackup,
}: ParlorTableShowcaseProps) {
  const [editingName, setEditingName] = useState(false);
  const [draftName, setDraftName] = useState(profile.name);
  const [inspectedCharacterId, setInspectedCharacterId] = useState<CharacterId | null>(null);

  const activeCharacter =
    CHARACTER_ROSTER.find((c) => c.id === profile.selectedCharacter) ?? CHARACTER_ROSTER[0];

  // Pick 3 spaced table rivals across from the hero from our active roster
  const priorityOrder: CharacterId[] = ['kano', 'munnabhai', 'jesal', 'vm', 'fouji', 'card_kid', 'byte'];
  const tableRivals = priorityOrder
    .filter((id, idx, arr) => arr.indexOf(id) === idx && id !== profile.selectedCharacter)
    .map((id) => CHARACTER_ROSTER.find((c) => c.id === id))
    .filter((c): c is NonNullable<typeof c> => Boolean(c))
    .slice(0, 3);

  const commitName = () => {
    const cleaned = draftName.trim().slice(0, 20);
    if (cleaned) onUpdateProfileName(cleaned);
    setEditingName(false);
  };

  return (
    <div className="space-y-2.5">
      {/* 1. Filigree Player Header Card */}
      <header className="relative rounded-2xl border border-[#C9A44C]/50 bg-gradient-to-b from-[#103A2B]/95 via-[#09281D]/95 to-[#061C14]/95 px-3 py-2 shadow-[inset_0_1px_0_rgba(255,241,186,0.2),0_8px_18px_rgba(0,0,0,0.35)]">
        <span
          aria-hidden="true"
          className="pointer-events-none absolute top-1.5 left-1.5 w-2.5 h-2.5 border-t border-l border-[#EED27E]/65 rounded-tl-[3px]"
        />
        <span
          aria-hidden="true"
          className="pointer-events-none absolute top-1.5 right-1.5 w-2.5 h-2.5 border-t border-r border-[#EED27E]/65 rounded-tr-[3px]"
        />
        <span
          aria-hidden="true"
          className="pointer-events-none absolute bottom-1.5 left-1.5 w-2.5 h-2.5 border-b border-l border-[#EED27E]/45 rounded-bl-[3px]"
        />
        <span
          aria-hidden="true"
          className="pointer-events-none absolute bottom-1.5 right-1.5 w-2.5 h-2.5 border-b border-r border-[#EED27E]/45 rounded-br-[3px]"
        />

        <div className="flex items-center justify-between gap-2">
          <div className="min-w-0 flex-1">
            {editingName ? (
              <div className="flex items-center gap-1.5">
                <input
                  type="text"
                  value={draftName}
                  onChange={(e) => setDraftName(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && commitName()}
                  maxLength={20}
                  aria-label="Edit player name"
                  className="px-2 py-1 text-xs bg-black/45 text-white border border-[#E7C66C] rounded-lg w-28 focus:outline-none"
                />
                <button
                  type="button"
                  onClick={commitName}
                  aria-label="Save player name"
                  className="p-1.5 bg-[#E7C66C] text-[#1A1306] rounded-lg cursor-pointer"
                >
                  <Check className="w-3.5 h-3.5" />
                </button>
              </div>
            ) : (
              <div className="flex items-center gap-1">
                <span className="font-display font-bold text-sm sm:text-base tracking-wide text-[#FFF7DF] uppercase truncate">
                  {profile.name}
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setDraftName(profile.name);
                    setEditingName(true);
                  }}
                  aria-label="Edit player name"
                  className="text-[#E7C66C]/80 hover:text-[#FFF0B8] cursor-pointer p-0.5 shrink-0"
                >
                  <Edit3 className="w-3.5 h-3.5" />
                </button>
              </div>
            )}

            <div className="mt-1 flex items-center gap-1.5 flex-wrap text-[10.5px] font-semibold">
              <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-[#0E4832] border border-emerald-400/40 text-emerald-200 whitespace-nowrap">
                Ready · Offline
              </span>
              <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-gradient-to-b from-[#3B2E13] to-[#231908] border border-[#EED27E]/55 text-[#F6DC8D] tabular-nums whitespace-nowrap">
                <Trophy className="w-3 h-3 text-[#EED27E]" aria-hidden="true" />
                ELO {profile.elo}
              </span>
            </div>
          </div>

          {/* Labeled Circular Gold Action Medallions */}
          <div className="flex items-start gap-1.5 sm:gap-2 shrink-0">
            <button
              type="button"
              onClick={() => onNavigateTab('leaderboard')}
              aria-label="Leaderboards"
              className="group flex flex-col items-center gap-0.5 cursor-pointer"
            >
              <span className="w-8 h-8 sm:w-9 sm:h-9 rounded-full bg-gradient-to-b from-[#235D45] to-[#0C2B1F] border border-[#EED27E]/75 shadow-[inset_0_1px_2px_rgba(255,244,200,0.35),0_3px_6px_rgba(0,0,0,0.45)] flex items-center justify-center text-[#F7E095] group-hover:border-[#FFF3C4] transition-all">
                <Trophy className="w-3.5 h-3.5 sm:w-4 sm:h-4" />
              </span>
              <span className="text-[9px] font-medium text-emerald-100/80 group-hover:text-[#F5DC8B]">
                Ranks
              </span>
            </button>

            <button
              type="button"
              onClick={() => onNavigateTab('customize')}
              aria-label="Club Settings"
              className="group flex flex-col items-center gap-0.5 cursor-pointer"
            >
              <span className="w-8 h-8 sm:w-9 sm:h-9 rounded-full bg-gradient-to-b from-[#235D45] to-[#0C2B1F] border border-[#EED27E]/75 shadow-[inset_0_1px_2px_rgba(255,244,200,0.35),0_3px_6px_rgba(0,0,0,0.45)] flex items-center justify-center text-[#F7E095] group-hover:border-[#FFF3C4] transition-all">
                <Palette className="w-3.5 h-3.5 sm:w-4 sm:h-4" />
              </span>
              <span className="text-[9px] font-medium text-emerald-100/80 group-hover:text-[#F5DC8B]">
                Settings
              </span>
            </button>

            <button
              type="button"
              onClick={() => onNavigateTab('kotlin')}
              aria-label="Mobile APK and code setup"
              className="group flex flex-col items-center gap-0.5 cursor-pointer"
            >
              <span className="w-8 h-8 sm:w-9 sm:h-9 rounded-full bg-gradient-to-b from-[#235D45] to-[#0C2B1F] border border-[#EED27E]/75 shadow-[inset_0_1px_2px_rgba(255,244,200,0.35),0_3px_6px_rgba(0,0,0,0.45)] flex items-center justify-center text-[#F7E095] group-hover:border-[#FFF3C4] transition-all">
                <Code2 className="w-3.5 h-3.5 sm:w-4 sm:h-4" />
              </span>
              <span className="text-[9px] font-medium text-emerald-100/80 group-hover:text-[#F5DC8B]">
                APK
              </span>
            </button>

            {onOpenBackup && (
              <button
                type="button"
                onClick={onOpenBackup}
                aria-label="Download raw material backups"
                className="group flex flex-col items-center gap-0.5 cursor-pointer"
              >
                <span className="w-8 h-8 sm:w-9 sm:h-9 rounded-full bg-gradient-to-b from-[#EED27E] to-[#B78D33] border border-[#FFF0B8] shadow-[inset_0_1px_2px_rgba(255,250,220,0.5),0_3px_6px_rgba(0,0,0,0.45)] flex items-center justify-center text-[#1A1306] group-hover:brightness-105 transition-all">
                  <Download className="w-3.5 h-3.5 sm:w-4 sm:h-4" />
                </span>
                <span className="text-[9px] font-semibold text-[#F5DC8B] group-hover:text-[#FFF0B8]">
                  Backup
                </span>
              </button>
            )}
          </div>
        </div>
      </header>

      {/* 2. Grounded Clubhouse Parlor Room & Perspective Oval Emerald Table */}
      <section aria-label="Clubhouse table showcase" className="space-y-2">
        <div className="flex items-center justify-between gap-2 px-0.5 text-[11px] sm:text-xs">
          <div className="font-display font-bold text-[#F5DC8B] truncate">
            {activeCharacter.name}
            <span className="hidden sm:inline font-sans font-normal text-emerald-200/70">
              {' '}
              · {activeCharacter.role}
            </span>
          </div>
          <span className="shrink-0 font-medium text-emerald-100/75">
            64 Card Games · Solo &amp; 2–8P
          </span>
        </div>

        {/* Rich Painted Parlor Room + Live Seated Characters + Painted Oval Card Table */}
        <div className="relative overflow-hidden rounded-2xl border border-[#C9A44C]/65 bg-[#190B05] shadow-[0_14px_30px_rgba(0,0,0,0.62)]">
          {/* Painted Parlor Room Artwork Backdrop */}
          <div className="pointer-events-none absolute inset-0" aria-hidden="true">
            <img
              src={parlorRoomUrl}
              alt=""
              draggable={false}
              className="w-full h-full object-cover object-top select-none"
            />
            <div className="absolute inset-0 bg-gradient-to-b from-black/10 via-black/15 to-[#0D0502]/80" />
            <div className="absolute inset-0 bg-[radial-gradient(ellipse_75%_55%_at_50%_42%,rgba(255,224,148,0.12),transparent_72%)]" />
          </div>

          {/* 4 Seated Characters Tucked Behind the Curved Emerald Card Table */}
          <div className="relative z-10 flex items-end justify-between gap-1.5 px-4 sm:px-9 pt-6 sm:pt-9 -mb-5 sm:-mb-7">
            {/* Hero Seat */}
            <div className="relative shrink-0">
              <div
                aria-hidden="true"
                className="pointer-events-none absolute left-1/2 -translate-x-1/2 bottom-1 w-[74px] sm:w-[92px] h-16 sm:h-20 rounded-t-[26px] bg-gradient-to-b from-[#6C2218] to-[#2F0B07] border border-[#C9A44C]/45 shadow-[inset_0_4px_10px_rgba(0,0,0,0.45)]"
              />
              <AnimatedToonCharacter
                characterId={profile.selectedCharacter}
                mood={lobbyMood}
                size="md"
                activeTurn={lobbyMood === 'think'}
                speechBubble={showLobbyBubble ? TOON_MOOD_META[lobbyMood].defaultBanter : null}
                onClick={onCycleMood}
                ariaLabel={`Tap ${activeCharacter.name} to react`}
              />
            </div>

            {/* 3 Rivals Seated Calmly Behind the Table Curve */}
            <div className="flex items-end justify-end gap-1 sm:gap-3 shrink-0 pr-0.5">
              {tableRivals.map((opp) => {
                const isByte = opp.id === 'byte';
                return (
                  <button
                    key={opp.id}
                    type="button"
                    onClick={() => {
                      setInspectedCharacterId(opp.id);
                      triggerHaptic('tap', hapticsEnabled);
                    }}
                    title={`${opp.name} · ${opp.role}`}
                    className="relative shrink-0 group flex flex-col items-center opacity-95 transition-opacity hover:opacity-100 cursor-pointer"
                  >
                    {!isByte && (
                      <span
                        aria-hidden="true"
                        className="pointer-events-none absolute left-1/2 -translate-x-1/2 bottom-1 w-10 sm:w-13 h-10 sm:h-12 rounded-t-2xl bg-gradient-to-b from-[#641F16] to-[#2B0A06] border border-[#C9A44C]/35"
                      />
                    )}
                    <div
                      className={
                        isByte
                          ? 'relative w-12 h-12 sm:w-16 sm:h-16 scale-[1.08] origin-bottom drop-shadow-[0_4px_8px_rgba(0,0,0,0.72)]'
                          : 'relative w-12 h-13 sm:w-15 sm:h-16 drop-shadow-[0_4px_8px_rgba(0,0,0,0.72)]'
                      }
                    >
                      <CharacterPuppetRig
                        id={opp.id as RigCharacterId}
                        mood="idle"
                      />
                    </div>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Foreground Detailed Hand-Painted Curved Oval Emerald Card Table */}
          <div className="relative z-20 px-1 sm:px-2 pb-1.5 select-none pointer-events-none">
            <img
              src="/assets/parlor_card_table.png"
              alt=""
              draggable={false}
              className="w-full h-auto block drop-shadow-[0_12px_22px_rgba(0,0,0,0.78)]"
            />
          </div>
        </div>

        {/* 3. Gold Medallion Avatar Bar */}
        <div className="space-y-1.5">
          <div className="flex items-center justify-between gap-2 px-0.5">
            <span className="text-[10.5px] font-display font-bold tracking-[0.14em] uppercase text-[#EED27E]/90">
              Choose Avatar
            </span>
            <button
              type="button"
              onClick={onCycleMood}
              className="px-2.5 py-0.5 rounded-lg bg-[#072017] hover:bg-[#0D3224] border border-[#C9A44C]/50 text-[11px] font-semibold text-[#F5DC8B] transition-colors cursor-pointer"
            >
              Mood: {TOON_MOOD_META[lobbyMood].label}
            </button>
          </div>

          <div
            className="flex items-center justify-between sm:justify-start gap-1.5 sm:gap-3 overflow-x-auto py-0.5"
            role="group"
            aria-label="Choose your character"
          >
            {CHARACTER_ROSTER.map((char) => {
              const active = profile.selectedCharacter === char.id;
              return (
                <button
                  key={char.id}
                  type="button"
                  onClick={() => {
                    setInspectedCharacterId(char.id);
                    triggerHaptic('tap', hapticsEnabled);
                  }}
                  title={`${char.name} · ${char.role}`}
                  aria-label={`Play as ${char.name}`}
                  aria-pressed={active}
                  className={`relative w-10 h-10 sm:w-11 sm:h-11 shrink-0 rounded-full flex items-center justify-center overflow-hidden border-2 transition-all cursor-pointer ${
                    active
                      ? 'bg-gradient-to-b from-[#1B5E44] to-[#0A2C1F] border-[#FFF0B8] ring-2 ring-[#EED27E]/70 shadow-[0_0_14px_rgba(238,210,126,0.45)] scale-105'
                      : 'bg-gradient-to-b from-[#103829] to-[#071D15] border-[#C9A44C]/55 opacity-85 hover:opacity-100 hover:border-[#EED27E]'
                  }`}
                >
                  {char.id === 'card_kid' ? (
                    <CardKidPortraitThumb className="w-9 h-9 sm:w-10 sm:h-10 rounded-full" />
                  ) : char.id === 'fouji' ? (
                    <FoujiPortraitThumb className="w-9 h-9 sm:w-10 sm:h-10 rounded-full" />
                  ) : char.id === 'kano' ? (
                    <KanoPortraitThumb className="w-9 h-9 sm:w-10 sm:h-10 rounded-full" />
                  ) : char.id === 'vm' ? (
                    <VmPortraitThumb className="w-9 h-9 sm:w-10 sm:h-10 rounded-full" />
                  ) : char.id === 'munnabhai' ? (
                    <MunnabhaiPortraitThumb className="w-9 h-9 sm:w-10 sm:h-10 rounded-full" />
                  ) : char.id === 'jesal' ? (
                    <JesalPortraitThumb className="w-9 h-9 sm:w-10 sm:h-10 rounded-full" />
                  ) : (
                    <OpponentSvg
                      id={char.id}
                      mood="idle"
                      useSeatedPose={false}
                      className="w-8 h-8 sm:w-9 sm:h-9"
                    />
                  )}
                </button>
              );
            })}
          </div>
        </div>
      </section>

      <CharacterInfoModal
        characterId={inspectedCharacterId}
        profile={profile}
        onSelectCharacter={onSelectCharacter}
        onLaunchGame={onLaunchGame}
        onClose={() => setInspectedCharacterId(null)}
      />
    </div>
  );
}
