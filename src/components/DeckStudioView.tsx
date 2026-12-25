import {
  ArrowLeft,
  Check,
  Clock,
  Palette,
  RotateCcw,
  SlidersHorizontal,
  User,
  Vibrate,
  Volume2,
  VolumeX,
} from 'lucide-react';
import {useState} from 'react';
import type {
  Card,
  CardBackStyle,
  CardFaceStyle,
  CharacterId,
  DeckCustomization,
  FeltTheme,
  GameMode,
  PlayerProfile,
  RoomTheme,
  TableSpeed,
  TurnTimerDuration,
} from '../types/game';
import {playCardSnap, triggerHaptic} from '../utils/feedback';
import {AnimatedToonCharacter, CHARACTER_ROSTER} from './AnimatedToonCharacter';
import {CharacterInfoModal} from './CharacterInfoModal';
import {ClubRegaleFeltWatermark} from './ClubRegaleFeltWatermark';
import {PlayingCard} from './PlayingCard';

type SettingsCategory = 'all' | 'themes' | 'avatar' | 'gameplay' | 'feel';

interface DeckStudioViewProps {
  customization: DeckCustomization;
  profile: PlayerProfile;
  selectedCharacter: CharacterId;
  onSelectCharacter: (id: CharacterId) => void;
  onLaunchGame?: (mode: GameMode) => void;
  onUpdate: (next: DeckCustomization) => void;
  onResetDefaults: () => void;
  onBackToLobby?: () => void;
}

const SAMPLE_HAND: Card[] = [
  {id: 'spades-A', suit: 'spades', rank: 'A'},
  {id: 'hearts-K', suit: 'hearts', rank: 'K'},
  {id: 'diamonds-Q', suit: 'diamonds', rank: 'Q'},
  {id: 'clubs-J', suit: 'clubs', rank: 'J'},
  {id: 'hearts-8', suit: 'hearts', rank: '8'},
];

const CARD_BACKS: {id: CardBackStyle; label: string; note: string}[] = [
  {id: 'emerald_filigree', label: 'Emerald Filigree', note: 'Gold linework on forest green'},
  {id: 'obsidian_bauhaus', label: 'Obsidian Bauhaus', note: 'Architectural slate & brass'},
  {id: 'linen_minimal', label: 'Minimalist Linen', note: 'Lightweight vector weave'},
  {id: 'crimson_arch', label: 'Crimson Arch', note: 'Classic tournament red'},
];

const CARD_FACES: {id: CardFaceStyle; label: string; note: string}[] = [
  {id: 'ivory', label: 'Classic Ivory', note: 'Warm stock paper tone'},
  {id: 'porcelain', label: 'Crisp Porcelain', note: 'High-contrast pure white'},
  {id: 'night_slate', label: 'Night Slate', note: 'Low-glare dark face'},
  {id: 'four_color', label: 'Four-Color Deck', note: 'Blue diamonds & green clubs'},
];

const ROOM_THEMES: {
  id: RoomTheme;
  label: string;
  tagline: string;
  roomBg: string;
  railBg: string;
  accent: string;
}[] = [
  {
    id: 'mahogany_parlor',
    label: 'Mahogany',
    tagline: 'Amber lamp · Walnut & brass',
    roomBg: 'radial-gradient(circle at 50% 25%, #2B180E 0%, #140B07 62%, #070403 100%)',
    railBg: 'linear-gradient(180deg, #985A34 0%, #4D2814 55%, #200E06 100%)',
    accent: '#EED27E',
  },
  {
    id: 'royal_vip',
    label: 'Royal VIP',
    tagline: 'Champagne glow · Ebony & gold',
    roomBg: 'radial-gradient(circle at 50% 25%, #211C18 0%, #100E0C 62%, #050404 100%)',
    railBg: 'linear-gradient(180deg, #4B433C 0%, #24201C 55%, #0F0D0B 100%)',
    accent: '#F3D785',
  },
  {
    id: 'heritage_teak',
    label: 'Teak Club',
    tagline: 'Lantern warmth · Copper & tan',
    roomBg: 'radial-gradient(circle at 50% 25%, #341E10 0%, #190E07 62%, #090503 100%)',
    railBg: 'linear-gradient(180deg, #B06D3B 0%, #66361A 55%, #2B1408 100%)',
    accent: '#F1B878',
  },
  {
    id: 'midnight_suite',
    label: 'Midnight',
    tagline: 'Silver-blue rim · Obsidian & steel',
    roomBg: 'radial-gradient(circle at 50% 25%, #161F30 0%, #0B101A 62%, #04060B 100%)',
    railBg: 'linear-gradient(180deg, #425066 0%, #1F2836 55%, #0C1119 100%)',
    accent: '#D2E0F2',
  },
];

const FELT_THEMES: {id: FeltTheme; label: string; bgClass: string}[] = [
  {id: 'emerald', label: 'Emerald', bgClass: 'bg-[#0F5132]'},
  {id: 'navy', label: 'Navy', bgClass: 'bg-[#0A192F]'},
  {id: 'slate', label: 'Slate', bgClass: 'bg-[#1E293B]'},
  {id: 'mahogany', label: 'Mahogany', bgClass: 'bg-[#3E2723]'},
];

const CATEGORIES: {id: SettingsCategory; label: string}[] = [
  {id: 'all', label: 'All'},
  {id: 'themes', label: 'Themes'},
  {id: 'avatar', label: 'Avatar'},
  {id: 'gameplay', label: 'Gameplay'},
  {id: 'feel', label: 'Feel'},
];

export function DeckStudioView({
  customization,
  profile,
  selectedCharacter,
  onSelectCharacter,
  onLaunchGame,
  onUpdate,
  onResetDefaults,
  onBackToLobby,
}: DeckStudioViewProps) {
  const [flippedIndex, setFlippedIndex] = useState<number | null>(null);
  const [inspectedCharacterId, setInspectedCharacterId] = useState<CharacterId | null>(null);
  const [category, setCategory] = useState<SettingsCategory>('all');

  const activeRoomTheme: RoomTheme = customization.roomTheme ?? 'mahogany_parlor';
  const feltBg =
    FELT_THEMES.find((f) => f.id === customization.feltTheme)?.bgClass ?? 'bg-[#0F5132]';

  const handleCardPreviewClick = (idx: number) => {
    triggerHaptic('tap', customization.hapticsEnabled);
    playCardSnap(customization.soundEnabled);
    setFlippedIndex((prev) => (prev === idx ? null : idx));
  };

  const showAvatar = category === 'all' || category === 'avatar';
  const showThemes = category === 'all' || category === 'themes';
  const showGameplay = category === 'all' || category === 'gameplay';
  const showFeel = category === 'all' || category === 'feel';

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          {onBackToLobby && (
            <button
              type="button"
              onClick={onBackToLobby}
              aria-label="Back to Lobby"
              className="w-10 h-10 rounded-full bg-[#1E1510] hover:bg-[#2A1E16] border border-[#EED27E]/50 text-[#EED27E] inline-flex items-center justify-center shrink-0 cursor-pointer transition-colors"
            >
              <ArrowLeft className="w-4 h-4" />
            </button>
          )}
          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-bold text-[#EED27E] tracking-wide">
              Club Settings
            </h1>
            <p className="text-xs sm:text-sm text-[#D6C7A9]/75 mt-0.5">
              Global preferences &amp; parlor appearance for all 64 tables.
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={onResetDefaults}
          className="px-4 py-2 text-xs font-semibold bg-[#1E1510] hover:bg-[#2A1E16] border border-[#EED27E]/35 text-[#F4E3B0] rounded-xl inline-flex items-center gap-1.5 self-start sm:self-auto cursor-pointer transition-colors"
        >
          <RotateCcw className="w-3.5 h-3.5 text-[#EED27E]" />
          Reset Defaults
        </button>
      </div>

      {/* Category Filter Tabs */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1">
        {CATEGORIES.map((cat) => {
          const active = category === cat.id;
          return (
            <button
              key={cat.id}
              type="button"
              onClick={() => {
                triggerHaptic('tap', customization.hapticsEnabled);
                setCategory(cat.id);
              }}
              className={`px-4 py-2 rounded-xl text-xs font-bold whitespace-nowrap shrink-0 border transition-colors cursor-pointer ${
                active
                  ? 'bg-[#EED27E] text-[#1A1204] border-[#EED27E]'
                  : 'bg-[#1E1510] text-white/85 border-[#EED27E]/25 hover:border-[#EED27E]/55'
              }`}
            >
              {cat.label}
            </button>
          );
        })}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Live Parlor Desk Table Preview */}
        <div
          className={`lg:col-span-5 lg:sticky lg:top-6 wood-desk-frame room-theme-${activeRoomTheme} p-2.5 sm:p-3.5 rounded-[30px] relative`}
        >
          <span
            aria-hidden="true"
            className="pointer-events-none absolute top-1.5 left-1/2 -translate-x-1/2 w-20 h-0.5 rounded-full bg-gradient-to-r from-transparent via-[var(--room-metal)]/65 to-transparent"
          />
          <div
            className={`${feltBg} felt-glow-surface wood-desk-inlay rounded-[20px] p-6 sm:p-8 text-white min-h-[340px] flex flex-col justify-between relative overflow-hidden`}
          >
            <ClubRegaleFeltWatermark compact />
            <div className="relative z-10 flex items-center justify-between text-xs text-white/80">
              <span>Tap any card to flip</span>
              <span>{customization.largeIndex ? 'Large Print Index' : 'Standard Index'}</span>
            </div>

            <div className="relative z-10 py-8 flex items-center justify-center">
              <div className="flex items-center justify-center -space-x-4 sm:-space-x-3">
                {SAMPLE_HAND.map((card, idx) => (
                  <div
                    key={card.id}
                    style={{transform: `rotate(${(idx - 2) * 4}deg)`}}
                    className="transition-transform"
                  >
                    <PlayingCard
                      card={card}
                      faceDown={flippedIndex === idx}
                      cardBack={customization.cardBack}
                      cardFace={customization.cardFace}
                      largeIndex={customization.largeIndex}
                      roundedCorners={customization.roundedCorners}
                      playable
                      size="lg"
                      dealIndex={idx}
                      onClick={() => handleCardPreviewClick(idx)}
                    />
                  </div>
                ))}
              </div>
            </div>

            <div className="relative z-10 flex items-center justify-between text-xs text-white/80 pt-4 border-t border-white/10">
              <span>Back: {CARD_BACKS.find((b) => b.id === customization.cardBack)?.label}</span>
              <span>Face: {CARD_FACES.find((f) => f.id === customization.cardFace)?.label}</span>
            </div>
          </div>
        </div>

        {/* Categorized Royal Parlor Settings */}
        <div className="lg:col-span-7 space-y-4">
          {showAvatar && (
            <section className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-5 space-y-4">
              <div className="flex items-center gap-3 pb-3 border-b border-[#EED27E]/15">
                <span className="w-8 h-8 rounded-lg bg-[#0F3325] border border-[#EED27E]/45 text-[#EED27E] flex items-center justify-center shrink-0">
                  <User className="w-4 h-4" />
                </span>
                <div>
                  <h2 className="text-sm font-bold text-[#EED27E]">Player &amp; Avatar</h2>
                  <p className="text-xs text-white/60">
                    Your 2D character reacts live on solo &amp; Wi-Fi tables.
                  </p>
                </div>
              </div>
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
                {CHARACTER_ROSTER.map((char) => {
                  const active = selectedCharacter === char.id;
                  return (
                    <button
                      key={char.id}
                      type="button"
                      onClick={() => {
                        triggerHaptic('tap', customization.hapticsEnabled);
                        setInspectedCharacterId(char.id);
                      }}
                      className={`relative p-3 rounded-xl border text-center flex flex-col items-center gap-1.5 transition-colors cursor-pointer ${
                        active
                          ? 'border-[#EED27E] bg-[#0F3325] ring-1 ring-[#EED27E]/50'
                          : 'border-[#EED27E]/18 bg-[#1E1510] hover:border-[#EED27E]/45'
                      }`}
                    >
                      {active && (
                        <span className="absolute top-2 right-2 w-4 h-4 rounded-full bg-[#EED27E] text-[#1A1204] flex items-center justify-center">
                          <Check className="w-2.5 h-2.5" strokeWidth={3} />
                        </span>
                      )}
                      <AnimatedToonCharacter
                        characterId={char.id}
                        mood={active ? 'happy' : 'idle'}
                        size="sm"
                      />
                      <div className="w-full min-w-0">
                        <div className="text-xs font-bold text-white truncate">{char.name}</div>
                        <div className="text-[10px] text-[#EED27E]/80 line-clamp-2 leading-tight mt-0.5">
                          {char.expressionStyle}
                        </div>
                      </div>
                    </button>
                  );
                })}
              </div>
            </section>
          )}

          {showThemes && (
            <section className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-5 space-y-5">
              <div className="flex items-center gap-3 pb-3 border-b border-[#EED27E]/15">
                <span className="w-8 h-8 rounded-lg bg-[#0F3325] border border-[#EED27E]/45 text-[#EED27E] flex items-center justify-center shrink-0">
                  <Palette className="w-4 h-4" />
                </span>
                <div>
                  <h2 className="text-sm font-bold text-[#EED27E]">Themes &amp; Table</h2>
                  <p className="text-xs text-white/60">
                    Room environment, felt surface, card back &amp; face palette.
                  </p>
                </div>
              </div>

              <div className="space-y-2.5">
                <h3 className="text-xs font-semibold text-white/85">Room Environment</h3>
                <div className="grid grid-cols-2 gap-2.5">
                  {ROOM_THEMES.map((room) => {
                    const active = activeRoomTheme === room.id;
                    return (
                      <button
                        key={room.id}
                        type="button"
                        onClick={() => {
                          triggerHaptic('tap', customization.hapticsEnabled);
                          onUpdate({...customization, roomTheme: room.id});
                        }}
                        className={`relative p-2.5 rounded-xl border text-left transition-colors cursor-pointer ${
                          active
                            ? 'bg-[#0F3325] ring-1 ring-[#EED27E]/45'
                            : 'border-[#EED27E]/18 bg-[#1E1510] hover:border-[#EED27E]/45'
                        }`}
                        style={{borderColor: active ? room.accent : undefined}}
                      >
                        <div
                          className="w-full h-12 rounded-lg border border-white/15 mb-2 relative overflow-hidden flex items-end justify-center p-1.5"
                          style={{background: room.roomBg}}
                        >
                          <span
                            aria-hidden="true"
                            className="w-full h-5 rounded-md border relative overflow-hidden flex items-center justify-center p-0.5"
                            style={{background: room.railBg, borderColor: `${room.accent}99`}}
                          >
                            <span
                              aria-hidden="true"
                              className={`w-full h-full rounded-[3px] ${feltBg} border`}
                              style={{borderColor: `${room.accent}70`}}
                            />
                          </span>
                          {active && (
                            <span
                              className="absolute top-1 right-1 w-4 h-4 rounded-full text-[#1A1204] flex items-center justify-center"
                              style={{backgroundColor: room.accent}}
                            >
                              <Check className="w-2.5 h-2.5" strokeWidth={3} />
                            </span>
                          )}
                        </div>
                        <div
                          className="text-xs font-bold leading-tight truncate"
                          style={{color: active ? room.accent : '#FFFFFF'}}
                        >
                          {room.label}
                        </div>
                        <div className="text-[10px] text-white/60 mt-0.5 truncate">
                          {room.tagline}
                        </div>
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="pt-4 border-t border-[#EED27E]/12 space-y-2.5">
                <h3 className="text-xs font-semibold text-white/85">Felt Surface</h3>
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
                  {FELT_THEMES.map((felt) => {
                    const active = customization.feltTheme === felt.id;
                    return (
                      <button
                        key={felt.id}
                        type="button"
                        onClick={() => {
                          triggerHaptic('tap', customization.hapticsEnabled);
                          onUpdate({...customization, feltTheme: felt.id});
                        }}
                        className={`relative p-2.5 rounded-xl border text-center transition-colors cursor-pointer ${
                          active
                            ? 'border-[#EED27E] ring-1 ring-[#EED27E]/50 bg-[#0F3325]'
                            : 'border-[#EED27E]/18 bg-[#1E1510] hover:border-[#EED27E]/45'
                        }`}
                      >
                        <div className={`w-full h-7 rounded-lg ${felt.bgClass} border border-white/15 mb-1.5 relative`}>
                          {active && (
                            <span className="absolute top-1 right-1 w-4 h-4 rounded-full bg-[#EED27E] text-[#1A1204] flex items-center justify-center">
                              <Check className="w-2.5 h-2.5" strokeWidth={3} />
                            </span>
                          )}
                        </div>
                        <div className={`text-xs font-semibold ${active ? 'text-[#EED27E]' : 'text-white'}`}>
                          {felt.label}
                        </div>
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="pt-4 border-t border-[#EED27E]/12 space-y-2.5">
                <h3 className="text-xs font-semibold text-white/85">Card Back Artwork</h3>
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
                  {CARD_BACKS.map((back) => {
                    const active = customization.cardBack === back.id;
                    return (
                      <button
                        key={back.id}
                        type="button"
                        onClick={() => {
                          triggerHaptic('tap', customization.hapticsEnabled);
                          onUpdate({...customization, cardBack: back.id});
                        }}
                        className={`relative p-3 rounded-xl border flex flex-col items-center gap-2 text-center transition-colors cursor-pointer ${
                          active
                            ? 'border-[#EED27E] bg-[#0F3325] ring-1 ring-[#EED27E]/50'
                            : 'border-[#EED27E]/18 bg-[#1E1510] hover:border-[#EED27E]/45'
                        }`}
                      >
                        {active && (
                          <span className="absolute top-2 right-2 w-4 h-4 rounded-full bg-[#EED27E] text-[#1A1204] flex items-center justify-center">
                            <Check className="w-2.5 h-2.5" strokeWidth={3} />
                          </span>
                        )}
                        <div className="pointer-events-none">
                          <PlayingCard
                            card={SAMPLE_HAND[0]}
                            faceDown
                            cardBack={back.id}
                            size="sm"
                          />
                        </div>
                        <div>
                          <div className={`text-xs font-bold leading-tight ${active ? 'text-[#EED27E]' : 'text-white'}`}>
                            {back.label}
                          </div>
                          <div className="text-[10px] text-white/55 mt-0.5 leading-snug">
                            {back.note}
                          </div>
                        </div>
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="pt-4 border-t border-[#EED27E]/12 space-y-2.5">
                <h3 className="text-xs font-semibold text-white/85">Card Face &amp; Suit Palette</h3>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                  {CARD_FACES.map((face) => {
                    const active = customization.cardFace === face.id;
                    return (
                      <button
                        key={face.id}
                        type="button"
                        onClick={() => {
                          triggerHaptic('tap', customization.hapticsEnabled);
                          onUpdate({...customization, cardFace: face.id});
                        }}
                        className={`p-3 text-left rounded-xl border flex items-center justify-between gap-2 transition-colors cursor-pointer ${
                          active
                            ? 'border-[#EED27E] bg-[#0F3325] ring-1 ring-[#EED27E]/50'
                            : 'border-[#EED27E]/18 bg-[#1E1510] hover:border-[#EED27E]/45'
                        }`}
                      >
                        <div>
                          <div className={`text-xs font-bold ${active ? 'text-[#EED27E]' : 'text-white'}`}>
                            {face.label}
                          </div>
                          <div className="text-[11px] text-white/55 mt-0.5">{face.note}</div>
                        </div>
                        {active && (
                          <span className="w-5 h-5 rounded-full bg-[#EED27E] text-[#1A1204] flex items-center justify-center shrink-0">
                            <Check className="w-3 h-3" strokeWidth={3} />
                          </span>
                        )}
                      </button>
                    );
                  })}
                </div>
              </div>
            </section>
          )}

          {showGameplay && (
            <section className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-5 space-y-4">
              <div className="flex items-center gap-3 pb-3 border-b border-[#EED27E]/15">
                <span className="w-8 h-8 rounded-lg bg-[#0F3325] border border-[#EED27E]/45 text-[#EED27E] flex items-center justify-center shrink-0">
                  <SlidersHorizontal className="w-4 h-4" />
                </span>
                <div>
                  <h2 className="text-sm font-bold text-[#EED27E]">Gameplay &amp; Timer</h2>
                  <p className="text-xs text-white/60">
                    Bot pacing, action pauses &amp; optional turn countdown.
                  </p>
                </div>
              </div>

              <div className="space-y-2">
                <div className="text-xs font-semibold text-white/85">Bot Speed</div>
                <div className="grid grid-cols-3 gap-2.5">
                  {(
                    [
                      {id: 'relaxed', label: 'Relaxed', note: 'Slow & clear'},
                      {id: 'normal', label: 'Normal', note: 'Balanced'},
                      {id: 'fast', label: 'Fast', note: 'Brisk play'},
                    ] as {id: TableSpeed; label: string; note: string}[]
                  ).map((opt) => {
                    const active = (customization.tableSpeed ?? 'normal') === opt.id;
                    return (
                      <button
                        key={opt.id}
                        type="button"
                        onClick={() => {
                          triggerHaptic('tap', customization.hapticsEnabled);
                          onUpdate({...customization, tableSpeed: opt.id});
                        }}
                        className={`p-3 rounded-xl border text-center transition-colors cursor-pointer ${
                          active
                            ? 'border-[#EED27E] bg-[#0F3325] text-[#EED27E]'
                            : 'border-[#EED27E]/18 bg-[#1E1510] text-white/85 hover:border-[#EED27E]/45'
                        }`}
                      >
                        <div className="text-xs font-bold">{opt.label}</div>
                        <div className="text-[10px] text-white/60 mt-0.5">{opt.note}</div>
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-2 border-t border-[#EED27E]/12">
                <button
                  type="button"
                  onClick={() => {
                    triggerHaptic('tap', customization.hapticsEnabled);
                    onUpdate({...customization, pauseOnAction: !(customization.pauseOnAction ?? true)});
                  }}
                  className="flex items-center justify-between p-3.5 rounded-xl border border-[#EED27E]/20 bg-[#1E1510] hover:border-[#EED27E]/45 cursor-pointer"
                >
                  <div className="text-left">
                    <div className="text-xs font-bold text-white">Action &amp; Penalty Pause</div>
                    <div className="text-[10px] text-white/55">Hold on +2/+4 &amp; trick wins</div>
                  </div>
                  <span
                    className={`text-[10px] font-extrabold px-2.5 py-1 rounded-md ${
                      (customization.pauseOnAction ?? true)
                        ? 'bg-[#EED27E] text-[#1A1204]'
                        : 'bg-[#2B2018] text-white/55'
                    }`}
                  >
                    {(customization.pauseOnAction ?? true) ? 'ON' : 'OFF'}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() => {
                    triggerHaptic('tap', customization.hapticsEnabled);
                    onUpdate({...customization, turnTimerEnabled: !customization.turnTimerEnabled});
                  }}
                  className="flex items-center justify-between p-3.5 rounded-xl border border-[#EED27E]/20 bg-[#1E1510] hover:border-[#EED27E]/45 cursor-pointer"
                >
                  <div className="text-left flex items-center gap-2">
                    <Clock className="w-4 h-4 text-[#EED27E] shrink-0" />
                    <div>
                      <div className="text-xs font-bold text-white">Turn Timer</div>
                      <div className="text-[10px] text-white/55">Countdown on your turn</div>
                    </div>
                  </div>
                  <span
                    className={`text-[10px] font-extrabold px-2.5 py-1 rounded-md ${
                      customization.turnTimerEnabled
                        ? 'bg-[#EED27E] text-[#1A1204]'
                        : 'bg-[#2B2018] text-white/55'
                    }`}
                  >
                    {customization.turnTimerEnabled ? 'ON' : 'OFF'}
                  </span>
                </button>
              </div>

              {customization.turnTimerEnabled && (
                <div className="space-y-2 pt-1">
                  <div className="text-xs font-medium text-white/75">Seconds per turn</div>
                  <div className="grid grid-cols-4 gap-2">
                    {([10, 15, 20, 30] as TurnTimerDuration[]).map((sec) => {
                      const active = (customization.turnTimerSeconds ?? 20) === sec;
                      return (
                        <button
                          key={sec}
                          type="button"
                          onClick={() => {
                            triggerHaptic('tap', customization.hapticsEnabled);
                            onUpdate({...customization, turnTimerSeconds: sec});
                          }}
                          className={`py-2 rounded-xl border text-xs font-bold tabular-nums cursor-pointer transition-colors ${
                            active
                              ? 'border-[#EED27E] bg-[#EED27E] text-[#1A1204]'
                              : 'border-[#EED27E]/20 bg-[#1E1510] text-white hover:border-[#EED27E]/45'
                          }`}
                        >
                          {sec}s
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}
            </section>
          )}

          {showFeel && (
            <section className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-5 space-y-4">
              <div className="flex items-center gap-3 pb-3 border-b border-[#EED27E]/15">
                <span className="w-8 h-8 rounded-lg bg-[#0F3325] border border-[#EED27E]/45 text-[#EED27E] flex items-center justify-center shrink-0">
                  <Vibrate className="w-4 h-4" />
                </span>
                <div>
                  <h2 className="text-sm font-bold text-[#EED27E]">Controls &amp; Feel</h2>
                  <p className="text-xs text-white/60">
                    Audio feedback, haptics &amp; card readability options.
                  </p>
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <button
                  type="button"
                  onClick={() => {
                    const next = !customization.hapticsEnabled;
                    if (next) triggerHaptic('deal', true);
                    onUpdate({...customization, hapticsEnabled: next});
                  }}
                  className="flex items-center justify-between p-3.5 rounded-xl border border-[#EED27E]/20 bg-[#1E1510] hover:border-[#EED27E]/45 cursor-pointer"
                >
                  <span className="inline-flex items-center gap-2 text-xs font-bold text-white">
                    <Vibrate className="w-4 h-4 text-[#EED27E]" />
                    Haptic Feedback
                  </span>
                  <span
                    className={`text-[10px] font-extrabold px-2.5 py-1 rounded-md ${
                      customization.hapticsEnabled
                        ? 'bg-[#EED27E] text-[#1A1204]'
                        : 'bg-[#2B2018] text-white/55'
                    }`}
                  >
                    {customization.hapticsEnabled ? 'ON' : 'OFF'}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() => {
                    const next = !customization.soundEnabled;
                    if (next) playCardSnap(true);
                    onUpdate({...customization, soundEnabled: next});
                  }}
                  className="flex items-center justify-between p-3.5 rounded-xl border border-[#EED27E]/20 bg-[#1E1510] hover:border-[#EED27E]/45 cursor-pointer"
                >
                  <span className="inline-flex items-center gap-2 text-xs font-bold text-white">
                    {customization.soundEnabled ? (
                      <Volume2 className="w-4 h-4 text-[#EED27E]" />
                    ) : (
                      <VolumeX className="w-4 h-4 text-white/45" />
                    )}
                    Card Snap Audio
                  </span>
                  <span
                    className={`text-[10px] font-extrabold px-2.5 py-1 rounded-md ${
                      customization.soundEnabled
                        ? 'bg-[#EED27E] text-[#1A1204]'
                        : 'bg-[#2B2018] text-white/55'
                    }`}
                  >
                    {customization.soundEnabled ? 'ON' : 'OFF'}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() =>
                    onUpdate({...customization, largeIndex: !customization.largeIndex})
                  }
                  className="flex items-center justify-between p-3.5 rounded-xl border border-[#EED27E]/20 bg-[#1E1510] hover:border-[#EED27E]/45 cursor-pointer"
                >
                  <span className="text-xs font-bold text-white">Large Corner Index</span>
                  <span className="text-[10px] font-extrabold px-2.5 py-1 rounded-md bg-[#EED27E]/15 text-[#EED27E]">
                    {customization.largeIndex ? 'LARGE' : 'STD'}
                  </span>
                </button>

                <button
                  type="button"
                  onClick={() =>
                    onUpdate({
                      ...customization,
                      roundedCorners:
                        customization.roundedCorners === 'classic' ? 'sharp' : 'classic',
                    })
                  }
                  className="flex items-center justify-between p-3.5 rounded-xl border border-[#EED27E]/20 bg-[#1E1510] hover:border-[#EED27E]/45 cursor-pointer"
                >
                  <span className="text-xs font-bold text-white">Corner Cut</span>
                  <span className="text-[10px] font-extrabold px-2.5 py-1 rounded-md bg-[#EED27E]/15 text-[#EED27E] uppercase">
                    {customization.roundedCorners}
                  </span>
                </button>
              </div>
            </section>
          )}

          <p className="text-[11px] text-white/45 text-center px-4">
            Tap the gear icon on any game card to override speed, timer, or special rules for that game only.
          </p>
        </div>
      </div>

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
