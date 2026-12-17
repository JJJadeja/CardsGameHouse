import {BellRing, X} from 'lucide-react';
import {AnimatePresence, motion} from 'motion/react';
import {useCallback, useEffect, useRef, useState} from 'react';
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

  const activeTabRef = useRef<ActiveTab>(activeTab);
  const wifiModalOpenRef = useRef<boolean>(wifiModalOpen);
  const suppressPopRef = useRef<boolean>(false);

  useEffect(() => {
    activeTabRef.current = activeTab;
  }, [activeTab]);

  useEffect(() => {
    wifiModalOpenRef.current = wifiModalOpen;
  }, [wifiModalOpen]);

  useEffect(() => {
    saveProfile(profile);
  }, [profile]);

  useEffect(() => {
    saveCustomization(customization);
  }, [customization]);

  useEffect(() => {
    saveAsyncMatches(asyncMatches);
  }, [asyncMatches]);

  useEffect(() => {
    try {
      window.history.replaceState({...window.history.state, deckhouseRoot: true}, '');
    } catch {
      // Ignore restricted history API contexts
    }
    const handlePopState = () => {
      if (suppressPopRef.current) {
        suppressPopRef.current = false;
        return;
      }
      if (wifiModalOpenRef.current) {
        setWifiModalOpen(false);
        return;
      }
      const ev = new CustomEvent('deckhouse:back', {cancelable: true});
      const shouldLeaveRoom = window.dispatchEvent(ev);
      if (!shouldLeaveRoom) {
        try {
          window.history.pushState({deckhouseTab: activeTabRef.current}, '');
        } catch {
          // Ignore
        }
        return;
      }
      if (activeTabRef.current !== 'lobby') {
        setActiveTab('lobby');
      }
    };
    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  const returnToLobby = useCallback(() => {
    setWifiModalOpen(false);
    setActiveTab('lobby');
    try {
      const st = window.history.state as {deckhouseTab?: string; deckhouseModal?: string} | null;
      if (st?.deckhouseTab || st?.deckhouseModal) {
        suppressPopRef.current = true;
        window.history.back();
        window.setTimeout(() => {
          suppressPopRef.current = false;
        }, 120);
      }
    } catch {
      // Ignore
    }
  }, []);

  const navigateToTab = useCallback(
    (nextTab: ActiveTab) => {
      if (nextTab === 'lobby') {
        returnToLobby();
        return;
      }
      if (nextTab !== activeTabRef.current) {
        try {
          if (activeTabRef.current === 'lobby') {
            window.history.pushState({deckhouseTab: nextTab}, '');
          } else {
            window.history.replaceState({deckhouseTab: nextTab}, '');
          }
        } catch {
          // Ignore
        }
        setActiveTab(nextTab);
      }
    },
    [returnToLobby],
  );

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
    navigateToTab('table');
  };

  const handleOpenWifiMode = (mode: 'host' | 'join') => {
    if (!wifiModalOpenRef.current) {
      try {
        window.history.pushState(
          {deckhouseModal: 'wifi', deckhouseTab: activeTabRef.current},
          '',
        );
      } catch {
        // Ignore
      }
    }
    setWifiInitialMode(mode);
    setWifiModalOpen(true);
  };

  const closeWifiModal = useCallback(() => {
    setWifiModalOpen(false);
    try {
      const st = window.history.state as {deckhouseModal?: string} | null;
      if (st?.deckhouseModal === 'wifi') {
        suppressPopRef.current = true;
        window.history.back();
        window.setTimeout(() => {
          suppressPopRef.current = false;
        }, 120);
      }
    } catch {
      // Ignore
    }
  }, []);

  const handleResumeAsyncMatch = (match: AsyncMatch) => {
    setSelectedGame(match.gameMode);
    setSelectedDifficulty(match.difficulty);
    setSelectedPlayStyle('async');
    navigateToTab('table');
  };

  return (
    <div className="min-h-screen flex flex-col bg-[#061812] text-slate-100">
      <TopBar activeTab={activeTab} onSelectTab={navigateToTab} />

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
                onNavigateTab={navigateToTab}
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
                onStartMatch={() => navigateToTab('table')}
                onBackToLobby={returnToLobby}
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
                onReturnLobby={returnToLobby}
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
                onBackToLobby={returnToLobby}
              />
            )}

            {activeTab === 'leaderboard' && (
              <LeaderboardSocialView profile={profile} onBackToLobby={returnToLobby} />
            )}

            {activeTab === 'kotlin' && <KotlinExportView onBackToLobby={returnToLobby} />}
          </motion.div>
        </AnimatePresence>
      </main>

      <footer className="border-t border-[#C9A44C]/20 bg-[#061812] py-5 px-4 sm:px-6 mt-8">
        <div className="max-w-5xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-4 text-xs text-emerald-100/60">
          <span>Club Regale · Offline Card Collection & Mobile Builds</span>
          <div className="flex items-center gap-6">
            <button
              type="button"
              onClick={() => navigateToTab('customize')}
              className="hover:text-[#F3D785] cursor-pointer"
            >
              Customize Deck
            </button>
            <button
              type="button"
              onClick={() => navigateToTab('kotlin')}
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
        onClose={closeWifiModal}
        onRoomJoined={(room) => setActiveWifiRoom(room)}
        onStartWifiTable={(room) => {
          setActiveWifiRoom(room);
          setSelectedGame(room.gameMode);
          setSelectedPlayStyle('wifi_local');
          setWifiModalOpen(false);
          try {
            window.history.replaceState({deckhouseTab: 'table'}, '');
          } catch {
            // Ignore
          }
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
