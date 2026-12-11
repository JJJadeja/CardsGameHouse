import {BellRing, X} from 'lucide-react';
import {AnimatePresence, motion} from 'motion/react';
import {useEffect, useState} from 'react';
import {DeckStudioView} from './components/DeckStudioView';
import {GameTableView} from './components/GameTableView';
import {KotlinExportView} from './components/KotlinExportView';
import {LeaderboardSocialView} from './components/LeaderboardSocialView';
import {LobbyView} from './components/LobbyView';
import {OpponentsView} from './components/OpponentsView';
import {OfflineIndicator} from './components/PWAInstallButton';
import {TopBar} from './components/TopBar';
import {WifiModal} from './components/WifiModal';
import type {
  AIDifficulty,
  ActiveTab,
  AsyncMatch,
  DeckCustomization,
  GameMode,
  PlayStyle,
  PlayerProfile,
  TurnNotificationToast,
  WifiRoom,
} from './types/game';
import {
  DEFAULT_CUSTOMIZATION,
  loadAsyncMatches,
  loadCustomization,
  loadProfile,
  saveAsyncMatches,
  saveCustomization,
  saveProfile,
} from './utils/storage';

export default function App() {
  const [activeTab, setActiveTab] = useState<ActiveTab>('lobby');
  const [profile, setProfile] = useState<PlayerProfile>(() => loadProfile());
  const [customization, setCustomization] = useState<DeckCustomization>(() => loadCustomization());
  const [asyncMatches, setAsyncMatches] = useState<AsyncMatch[]>(() => loadAsyncMatches());

  const [selectedGame, setSelectedGame] = useState<GameMode>('spades');
  const [selectedDifficulty, setSelectedDifficulty] = useState<AIDifficulty>('tactical');
  const [selectedPlayStyle, setSelectedPlayStyle] = useState<PlayStyle>('offline_ai');
  const [requestedPlayers, setRequestedPlayers] = useState<number | null>(null);

  const [wifiModalOpen, setWifiModalOpen] = useState(false);
  const [wifiInitialMode, setWifiInitialMode] = useState<'host' | 'join'>('host');
  const [activeWifiRoom, setActiveWifiRoom] = useState<WifiRoom | null>(null);
  const [toast, setToast] = useState<TurnNotificationToast | null>(null);

  useEffect(() => {
    saveProfile(profile);
  }, [profile]);

  useEffect(() => {
    saveCustomization(customization);
  }, [customization]);

  useEffect(() => {
    saveAsyncMatches(asyncMatches);
  }, [asyncMatches]);

  const handleMatchComplete = (won: boolean, gameMode: GameMode, chipDelta = 0) => {
    setProfile((prev) => {
      const nextStreak = won ? prev.winStreak + 1 : 0;
      const eloChange = won ? 18 : -11;
      const updated: PlayerProfile = {
        ...prev,
        elo: Math.max(800, prev.elo + eloChange),
        wins: prev.wins + (won ? 1 : 0),
        matchesPlayed: prev.matchesPlayed + 1,
        winStreak: nextStreak,
        bestStreak: Math.max(prev.bestStreak, nextStreak),
        chips: Math.max(100, prev.chips + chipDelta),
        favoriteGame: gameMode,
      };
      fetch('/api/leaderboard', {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({
          id: updated.id,
          name: updated.name,
          elo: updated.elo,
          wins: updated.wins,
          matches: updated.matchesPlayed,
          favoriteGame: updated.favoriteGame,
        }),
      }).catch(() => {});
      return updated;
    });
  };

  const handleToggleFavoriteGame = (mode: GameMode) => {
    setProfile((prev) => {
      const exists = prev.favoriteGames.includes(mode);
      return {
        ...prev,
        favoriteGames: exists
          ? prev.favoriteGames.filter((m) => m !== mode)
          : [...prev.favoriteGames, mode],
      };
    });
  };

  const handleLaunchGame = (mode: GameMode) => {
    setSelectedGame(mode);
    setSelectedPlayStyle('offline_ai');
    setActiveTab('table');
  };

  const handleOpenWifiMode = (mode: 'host' | 'join') => {
    setWifiInitialMode(mode);
    setWifiModalOpen(true);
  };

  const handleResumeAsyncMatch = (match: AsyncMatch) => {
    setSelectedGame(match.gameMode);
    setSelectedDifficulty(match.difficulty);
    setSelectedPlayStyle('async');
    setActiveTab('table');
  };

  return (
    <div className="min-h-screen flex flex-col bg-[#061812] text-slate-100">
      <TopBar activeTab={activeTab} onSelectTab={setActiveTab} />

      <main className="flex-1">
        <AnimatePresence mode="wait">
          <motion.div
            key={activeTab}
            initial={{opacity: 0, y: 6}}
            animate={{opacity: 1, y: 0}}
            exit={{opacity: 0, y: -4}}
            transition={{duration: 0.16, ease: [0.16, 1, 0.3, 1]}}
          >
            {activeTab === 'lobby' && (
              <LobbyView
                profile={profile}
                customization={customization}
                requestedPlayers={requestedPlayers}
                onChangeRequestedPlayers={setRequestedPlayers}
                onUpdateProfileName={(name) => setProfile((p) => ({...p, name}))}
                onSelectCharacter={(selectedCharacter) =>
                  setProfile((p) => ({...p, selectedCharacter}))
                }
                onToggleFavoriteGame={handleToggleFavoriteGame}
                onLaunchGame={handleLaunchGame}
                onNavigateTab={setActiveTab}
                asyncMatches={asyncMatches}
                onResumeAsyncMatch={handleResumeAsyncMatch}
              />
            )}

            {activeTab === 'opponents' && (
              <OpponentsView
                selectedOpponent={profile.selectedOpponent}
                selectedDifficulty={selectedDifficulty}
                onSelectOpponent={(id, diff) => {
                  setProfile((p) => ({...p, selectedOpponent: id}));
                  setSelectedDifficulty(diff);
                }}
                onStartMatch={() => setActiveTab('table')}
              />
            )}

            {activeTab === 'table' && (
              <GameTableView
                gameMode={selectedGame}
                difficulty={selectedDifficulty}
                playStyle={selectedPlayStyle}
                requestedPlayers={requestedPlayers}
                onChangeRequestedPlayers={setRequestedPlayers}
                profile={profile}
                customization={customization}
                wifiRoom={activeWifiRoom}
                onUpdateWifiRoom={setActiveWifiRoom}
                onOpenWifiModal={(mode = 'host') => handleOpenWifiMode(mode)}
                onUpdateCustomization={setCustomization}
                onMatchComplete={handleMatchComplete}
                onReturnLobby={() => setActiveTab('lobby')}
              />
            )}

            {activeTab === 'customize' && (
              <DeckStudioView
                customization={customization}
                selectedCharacter={profile.selectedCharacter}
                onSelectCharacter={(selectedCharacter) =>
                  setProfile((p) => ({...p, selectedCharacter}))
                }
                onUpdate={setCustomization}
                onResetDefaults={() => setCustomization(DEFAULT_CUSTOMIZATION)}
              />
            )}

            {activeTab === 'leaderboard' && <LeaderboardSocialView profile={profile} />}

            {activeTab === 'kotlin' && <KotlinExportView />}
          </motion.div>
        </AnimatePresence>
      </main>

      <footer className="border-t border-[#C9A44C]/20 bg-[#061812] py-5 px-4 sm:px-6 mt-8">
        <div className="max-w-5xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-4 text-xs text-emerald-100/60">
          <span>Deckhouse · Offline Card Collection & Mobile Builds</span>
          <div className="flex items-center gap-6">
            <button
              type="button"
              onClick={() => setActiveTab('customize')}
              className="hover:text-[#F3D785] cursor-pointer"
            >
              Customize Deck
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('kotlin')}
              className="hover:text-[#F3D785] cursor-pointer"
            >
              Expo.dev & Kotlin APK
            </button>
          </div>
        </div>
      </footer>

      <WifiModal
        isOpen={wifiModalOpen}
        initialMode={wifiInitialMode}
        profile={profile}
        selectedGame={selectedGame}
        activeRoom={activeWifiRoom}
        onClose={() => setWifiModalOpen(false)}
        onRoomJoined={(room) => setActiveWifiRoom(room)}
        onStartWifiTable={(room) => {
          setActiveWifiRoom(room);
          setSelectedGame(room.gameMode);
          setSelectedPlayStyle('wifi_local');
          setWifiModalOpen(false);
          setActiveTab('table');
        }}
      />

      <AnimatePresence>
        {toast && (
          <motion.div
            initial={{opacity: 0, y: 16}}
            animate={{opacity: 1, y: 0}}
            exit={{opacity: 0, y: 16}}
            className="fixed bottom-5 right-5 z-50 max-w-sm w-full bg-[#0D2E23] text-white rounded-2xl p-4 shadow-xl border border-[#C9A44C]/60 flex items-start gap-3"
          >
            <BellRing className="w-5 h-5 text-[#EED27E] shrink-0 mt-0.5" />
            <div className="flex-1 min-w-0">
              <div className="text-sm font-semibold">{toast.title}</div>
              <p className="text-xs text-emerald-100/80 mt-0.5">{toast.body}</p>
            </div>
            <button
              type="button"
              onClick={() => setToast(null)}
              aria-label="Dismiss notification"
              className="text-slate-400 hover:text-white cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          </motion.div>
        )}
      </AnimatePresence>
      <OfflineIndicator />
    </div>
  );
}
