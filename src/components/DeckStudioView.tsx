import {ArrowLeft, Clock, Gauge, RotateCcw, Vibrate, Volume2, VolumeX} from 'lucide-react';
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
  TableSpeed,
  TurnTimerDuration,
} from '../types/game';
import {playCardSnap, triggerHaptic} from '../utils/feedback';
import {AnimatedToonCharacter, CHARACTER_ROSTER} from './AnimatedToonCharacter';
import {CharacterInfoModal} from './CharacterInfoModal';
import {ClubRegaleFeltWatermark} from './ClubRegaleFeltWatermark';
import {PlayingCard} from './PlayingCard';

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

const FELT_THEMES: {id: FeltTheme; label: string; bgClass: string}[] = [
  {id: 'emerald', label: 'Classic Emerald', bgClass: 'bg-[#0F5132]'},
  {id: 'navy', label: 'Velvet Navy', bgClass: 'bg-[#0A192F]'},
  {id: 'slate', label: 'Charcoal Slate', bgClass: 'bg-[#1E293B]'},
  {id: 'mahogany', label: 'Deep Mahogany', bgClass: 'bg-[#3E2723]'},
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

  const feltBg =
    FELT_THEMES.find((f) => f.id === customization.feltTheme)?.bgClass ?? 'bg-[#0F5132]';

  const handleCardPreviewClick = (idx: number) => {
    triggerHaptic('tap', customization.hapticsEnabled);
    playCardSnap(customization.soundEnabled);
    setFlippedIndex((prev) => (prev === idx ? null : idx));
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-start gap-3">
          {onBackToLobby && (
            <button
              type="button"
              onClick={onBackToLobby}
              aria-label="Back to Lobby"
              className="mt-1 px-3 py-2 rounded-xl bg-white/10 hover:bg-white/20 border border-white/15 text-white text-xs font-bold inline-flex items-center gap-1.5 shrink-0 cursor-pointer"
            >
              <ArrowLeft className="w-3.5 h-3.5" />
              Lobby
            </button>
          )}
          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-bold text-white">Deck Studio</h1>
            <p className="text-sm text-slate-400 mt-1">
              Customize card backs, face palettes, table felt, and tactile haptics.
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={onResetDefaults}
          className="px-4 py-2 text-xs font-semibold bg-white/10 hover:bg-white/15 border border-white/10 text-white rounded-xl inline-flex items-center gap-1.5 self-start cursor-pointer"
        >
          <RotateCcw className="w-3.5 h-3.5" />
          Reset Defaults
        </button>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Live Wooden Desk Table Preview */}
        <div className="lg:col-span-6 wood-desk-frame p-2.5 sm:p-3.5 rounded-[30px] relative">
          <span
            aria-hidden="true"
            className="pointer-events-none absolute top-1.5 left-1/2 -translate-x-1/2 w-20 h-0.5 rounded-full bg-gradient-to-r from-transparent via-[#F7E5A8]/65 to-transparent"
          />
          <div
            className={`${feltBg} felt-glow-surface wood-desk-inlay rounded-[20px] p-6 sm:p-10 text-white min-h-[360px] flex flex-col justify-between relative overflow-hidden`}
          >
            <ClubRegaleFeltWatermark compact />
            <div className="relative z-10 flex items-center justify-between text-xs text-white/80">
              <span>Tap any card to flip</span>
              <span>{customization.largeIndex ? 'Large Print Index' : 'Standard Index'}</span>
            </div>

            <div className="relative z-10 py-10 flex items-center justify-center">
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

            <div className="flex items-center justify-between text-xs text-white/80 pt-4 border-t border-white/10">
              <span>Back: {CARD_BACKS.find((b) => b.id === customization.cardBack)?.label}</span>
              <span>Face: {CARD_FACES.find((f) => f.id === customization.cardFace)?.label}</span>
            </div>
          </div>
        </div>

        {/* Dark Material Game Customizer */}
        <div className="lg:col-span-6 bg-[#131E1A] border border-white/10 rounded-3xl p-6 sm:p-7 space-y-6">
          <div className="space-y-3">
            <div>
              <h2 className="text-sm font-semibold text-white">Your Table Character (Solo & Wi-Fi)</h2>
              <p className="text-xs text-slate-400 mt-0.5">
                Each character reacts automatically with their own facial expressions on table events.
              </p>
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
                    className={`p-2.5 rounded-xl border text-left flex flex-col items-center gap-1.5 transition-colors cursor-pointer ${
                      active
                        ? 'border-[#EED27E] bg-[#0F3325] ring-1 ring-[#EED27E]/60'
                        : 'border-white/10 bg-white/5 hover:border-white/25'
                    }`}
                  >
                    <AnimatedToonCharacter
                      characterId={char.id}
                      mood={active ? 'happy' : 'idle'}
                      size="sm"
                    />
                    <div className="text-center w-full">
                      <div className="text-xs font-bold text-white truncate">{char.name}</div>
                      <div className="text-[10px] text-emerald-200/75 truncate">{char.expressionStyle}</div>
                    </div>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="space-y-3">
            <h2 className="text-sm font-semibold text-white">Card Back Artwork</h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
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
                    className={`p-3.5 text-left rounded-xl border transition-colors cursor-pointer ${
                      active
                        ? 'border-emerald-400 bg-emerald-950/60 ring-1 ring-emerald-400/50'
                        : 'border-white/10 bg-white/5 hover:border-white/25'
                    }`}
                  >
                    <div className="text-sm font-semibold text-white">{back.label}</div>
                    <div className="text-xs text-slate-400 mt-0.5">{back.note}</div>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="space-y-3">
            <h2 className="text-sm font-semibold text-white">Card Face & Suit Palette</h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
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
                    className={`p-3.5 text-left rounded-xl border transition-colors cursor-pointer ${
                      active
                        ? 'border-emerald-400 bg-emerald-950/60 ring-1 ring-emerald-400/50'
                        : 'border-white/10 bg-white/5 hover:border-white/25'
                    }`}
                  >
                    <div className="text-sm font-semibold text-white">{face.label}</div>
                    <div className="text-xs text-slate-400 mt-0.5">{face.note}</div>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="space-y-3">
            <h2 className="text-sm font-semibold text-white">Table Felt Surface</h2>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              {FELT_THEMES.map((felt) => {
                const active = customization.feltTheme === felt.id;
                return (
                  <button
                    key={felt.id}
                    type="button"
                    onClick={() => onUpdate({...customization, feltTheme: felt.id})}
                    className={`p-3 rounded-xl border text-left transition-colors cursor-pointer ${
                      active
                        ? 'border-emerald-400 ring-1 ring-emerald-400/50 bg-emerald-950/50'
                        : 'border-white/10 bg-white/5'
                    }`}
                  >
                    <div className={`w-full h-6 rounded-md ${felt.bgClass} border border-white/15 mb-2`} />
                    <div className="text-xs font-medium text-white">{felt.label}</div>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="pt-4 border-t border-white/10 grid grid-cols-1 sm:grid-cols-2 gap-3">
            <button
              type="button"
              onClick={() => {
                const next = !customization.hapticsEnabled;
                if (next) triggerHaptic('deal', true);
                onUpdate({...customization, hapticsEnabled: next});
              }}
              className="flex items-center justify-between p-3.5 rounded-xl border border-white/10 bg-white/5 hover:bg-white/10 cursor-pointer"
            >
              <span className="inline-flex items-center gap-2 text-sm font-medium text-white">
                <Vibrate className="w-4 h-4 text-emerald-400" />
                Haptic Feedback
              </span>
              <span className="text-xs font-semibold text-emerald-300">
                {customization.hapticsEnabled ? 'On' : 'Off'}
              </span>
            </button>

            <button
              type="button"
              onClick={() => {
                const next = !customization.soundEnabled;
                if (next) playCardSnap(true);
                onUpdate({...customization, soundEnabled: next});
              }}
              className="flex items-center justify-between p-3.5 rounded-xl border border-white/10 bg-white/5 hover:bg-white/10 cursor-pointer"
            >
              <span className="inline-flex items-center gap-2 text-sm font-medium text-white">
                {customization.soundEnabled ? (
                  <Volume2 className="w-4 h-4 text-emerald-400" />
                ) : (
                  <VolumeX className="w-4 h-4 text-slate-400" />
                )}
                Card Snap Audio
              </span>
              <span className="text-xs font-semibold text-emerald-300">
                {customization.soundEnabled ? 'On' : 'Off'}
              </span>
            </button>

            <button
              type="button"
              onClick={() =>
                onUpdate({...customization, largeIndex: !customization.largeIndex})
              }
              className="flex items-center justify-between p-3.5 rounded-xl border border-white/10 bg-white/5 hover:bg-white/10 cursor-pointer"
            >
              <span className="text-sm font-medium text-white">Large Corner Index</span>
              <span className="text-xs font-semibold text-emerald-300">
                {customization.largeIndex ? 'Large' : 'Standard'}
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
              className="flex items-center justify-between p-3.5 rounded-xl border border-white/10 bg-white/5 hover:bg-white/10 cursor-pointer"
            >
              <span className="text-sm font-medium text-white">Corner Cut</span>
              <span className="text-xs font-semibold text-emerald-300 capitalize">
                {customization.roundedCorners}
              </span>
            </button>
          </div>

          {/* Table Speed & Turn Timer Settings */}
          <div className="pt-4 border-t border-white/10 space-y-4">
            <div>
              <h2 className="text-sm font-semibold text-white inline-flex items-center gap-2">
                <Gauge className="w-4 h-4 text-[#EED27E]" />
                Table Speed &amp; Timer
              </h2>
              <p className="text-xs text-slate-400 mt-0.5">
                Adjust bot tempo, action pauses (+2/+4, tricks), and optional player turn countdown.
              </p>
            </div>

            <div className="space-y-2">
              <div className="text-xs font-medium text-emerald-100/80">Bot Speed</div>
              <div className="grid grid-cols-3 gap-2">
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

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <button
                type="button"
                onClick={() => {
                  triggerHaptic('tap', customization.hapticsEnabled);
                  onUpdate({...customization, pauseOnAction: !(customization.pauseOnAction ?? true)});
                }}
                className="flex items-center justify-between p-3.5 rounded-xl border border-white/10 bg-white/5 hover:bg-white/10 cursor-pointer"
              >
                <span className="text-sm font-medium text-white">Action &amp; Penalty Pause</span>
                <span
                  className={`text-xs font-semibold ${
                    (customization.pauseOnAction ?? true) ? 'text-emerald-300' : 'text-slate-400'
                  }`}
                >
                  {(customization.pauseOnAction ?? true) ? 'On' : 'Off'}
                </span>
              </button>

              <button
                type="button"
                onClick={() => {
                  triggerHaptic('tap', customization.hapticsEnabled);
                  onUpdate({...customization, turnTimerEnabled: !customization.turnTimerEnabled});
                }}
                className="flex items-center justify-between p-3.5 rounded-xl border border-white/10 bg-white/5 hover:bg-white/10 cursor-pointer"
              >
                <span className="inline-flex items-center gap-2 text-sm font-medium text-white">
                  <Clock className="w-4 h-4 text-[#EED27E]" />
                  Turn Timer
                </span>
                <span
                  className={`text-xs font-semibold ${
                    customization.turnTimerEnabled ? 'text-emerald-300' : 'text-slate-400'
                  }`}
                >
                  {customization.turnTimerEnabled ? 'On' : 'Off'}
                </span>
              </button>
            </div>

            {customization.turnTimerEnabled && (
              <div className="space-y-2">
                <div className="text-xs font-medium text-emerald-100/80">Seconds Per Turn</div>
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
                            : 'border-white/10 bg-white/5 text-white hover:border-white/25'
                        }`}
                      >
                        {sec}s
                      </button>
                    );
                  })}
                </div>
              </div>
            )}
          </div>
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
