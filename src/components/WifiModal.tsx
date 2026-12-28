import {ArrowLeft, CheckCircle2, Play, RefreshCw, Users, Wifi, X} from 'lucide-react';
import {useEffect, useState} from 'react';
import type {GameMode, PlayerProfile, WifiRoom} from '../types/game';
import {AnimatedToonCharacter} from './AnimatedToonCharacter';

interface WifiModalProps {
  isOpen: boolean;
  initialMode?: 'host' | 'join';
  profile: PlayerProfile;
  selectedGame: GameMode;
  activeRoom: WifiRoom | null;
  onClose: () => void;
  onRoomJoined: (room: WifiRoom) => void;
  onStartWifiTable: (room: WifiRoom) => void;
}

const SOLO_MODES: GameMode[] = [
  'solitaire',
  'spider',
  'freecell',
  'pyramid',
  'tripeaks',
  'golf',
  'memory',
  'highlow',
  'videopoker',
];

export function WifiModal({
  isOpen,
  initialMode = 'host',
  profile,
  selectedGame,
  activeRoom,
  onClose,
  onRoomJoined,
  onStartWifiTable,
}: WifiModalProps) {
  const safeDefaultGame: GameMode = SOLO_MODES.includes(selectedGame) ? 'spades' : selectedGame;
  const [mode, setMode] = useState<'host' | 'join'>(initialMode);
  const [hostGame, setHostGame] = useState<GameMode>(safeDefaultGame);
  const [maxPlayers, setMaxPlayers] = useState<number>(4);
  const [joinCode, setJoinCode] = useState('');
  const [discoveredRooms, setDiscoveredRooms] = useState<WifiRoom[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (isOpen) {
      setMode(initialMode);
      setHostGame(safeDefaultGame);
    }
  }, [isOpen, initialMode, safeDefaultGame]);

  const fetchRooms = async () => {
    try {
      const res = await fetch('/api/rooms');
      if (res.ok) {
        const data = await res.json();
        setDiscoveredRooms(data.rooms ?? []);
      }
    } catch {
      // Ignore offline error
    }
  };

  useEffect(() => {
    if (!isOpen) return;
    fetchRooms();
    const timer = window.setInterval(fetchRooms, 3000);
    return () => window.clearInterval(timer);
  }, [isOpen]);

  useEffect(() => {
    if (!isOpen || !activeRoom) return;
    const timer = window.setInterval(async () => {
      try {
        const res = await fetch(`/api/rooms/${activeRoom.code}`);
        if (res.ok) {
          const data = await res.json();
          if (data.room) onRoomJoined(data.room);
        }
      } catch {
        // Ignore
      }
    }, 2000);
    return () => window.clearInterval(timer);
  }, [isOpen, activeRoom, onRoomJoined]);

  if (!isOpen) return null;

  const handleHostRoom = async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await fetch('/api/rooms', {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({
          hostName: profile.name,
          playerId: profile.id,
          avatarId: profile.selectedCharacter,
          gameMode: hostGame,
          maxPlayers: hostGame === 'blackjack' ? 2 : maxPlayers,
        }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Could not host Wi-Fi room.');
      onRoomJoined(data.room);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Network error hosting table.');
    } finally {
      setLoading(false);
    }
  };

  const handleJoinRoom = async (codeToJoin: string) => {
    const normalized = codeToJoin.trim().toUpperCase();
    if (!normalized) {
      setError('Enter a valid Wi-Fi room code (e.g. WIFI-4821).');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const res = await fetch(`/api/rooms/${normalized}/join`, {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({
          playerId: profile.id,
          playerName: profile.name,
          avatarId: profile.selectedCharacter,
        }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Unable to join room.');
      onRoomJoined(data.room);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to reach local host.');
    } finally {
      setLoading(false);
    }
  };

  const handleLaunch = async () => {
    if (!activeRoom) return;
    setLoading(true);
    try {
      const res = await fetch(`/api/rooms/${activeRoom.code}/sync`, {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({status: 'playing', fillBots: true}),
      });
      const data = await res.json();
      onStartWifiTable(data.room ?? activeRoom);
    } catch {
      onStartWifiTable(activeRoom);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-[#131E1A] text-white border border-white/15 rounded-3xl max-w-lg w-full p-6 sm:p-8 space-y-6 shadow-2xl">
        <div className="flex items-start justify-between gap-4">
          <div className="flex items-start gap-3">
            <button
              type="button"
              onClick={onClose}
              aria-label="Back"
              className="mt-0.5 px-2.5 py-1.5 rounded-xl bg-white/10 hover:bg-white/20 border border-white/15 text-white text-xs font-bold inline-flex items-center gap-1 shrink-0 cursor-pointer"
            >
              <ArrowLeft className="w-3.5 h-3.5" />
              Back
            </button>
            <div>
              <h2 className="font-display text-2xl font-bold text-white">Wi-Fi Host & Join</h2>
              <p className="text-sm text-slate-400 mt-1">
                Host a local table or join a friend using a Wi-Fi room code.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close Wi-Fi modal"
            className="p-1.5 text-slate-400 hover:text-white cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {activeRoom ? (
          <div className="space-y-5">
            <div className="p-4 rounded-2xl bg-emerald-950/70 border border-emerald-500/30 flex items-center justify-between">
              <div>
                <div className="text-xs text-emerald-300 font-medium">Connected Local Table</div>
                <div className="font-mono text-2xl font-bold text-white tabular-nums mt-0.5">
                  {activeRoom.code}
                </div>
              </div>
              <div className="text-right text-xs text-slate-300">
                <div className="font-medium capitalize">{activeRoom.gameMode}</div>
                <div className="tabular-nums">
                  {activeRoom.players.length} / {activeRoom.maxPlayers} Seated
                </div>
              </div>
            </div>

            <div className="space-y-2">
              <div className="text-xs font-medium text-slate-400">Seated Players</div>
              <div className="divide-y divide-white/10 border border-white/10 rounded-xl bg-black/20">
                {activeRoom.players.map((p) => (
                  <div key={p.id} className="px-4 py-2 flex items-center justify-between text-sm">
                    <span className="inline-flex items-center gap-2.5 font-medium text-white">
                      <AnimatedToonCharacter
                        characterId={p.avatarId ?? 'card_kid'}
                        mood="idle"
                        size="sm"
                        className="scale-75 -my-4 -mx-2"
                      />
                      <span>
                        {p.name} {p.isHost ? '(Host)' : ''}
                      </span>
                    </span>
                    <span className="inline-flex items-center gap-1 text-xs text-emerald-400">
                      <CheckCircle2 className="w-3.5 h-3.5" />
                      Ready
                    </span>
                  </div>
                ))}
              </div>
              <p className="text-xs text-slate-400">
                Open seats will be filled automatically by Adaptive AI bots when dealing.
              </p>
            </div>

            <div className="flex items-center justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={handleLaunch}
                disabled={loading}
                className="px-5 py-2.5 bg-amber-400 hover:bg-amber-300 text-slate-950 text-sm font-bold rounded-xl inline-flex items-center gap-2 cursor-pointer"
              >
                <Play className="w-4 h-4 fill-current" />
                Deal Wi-Fi Table
              </button>
            </div>
          </div>
        ) : (
          <>
            <div className="inline-flex p-1 bg-black/30 border border-white/10 rounded-xl w-full">
              <button
                type="button"
                onClick={() => {
                  setMode('host');
                  setError(null);
                }}
                className={`flex-1 py-2 text-xs font-semibold rounded-lg transition-colors cursor-pointer ${
                  mode === 'host' ? 'bg-emerald-400 text-slate-950' : 'text-slate-300'
                }`}
              >
                Host New Table
              </button>
              <button
                type="button"
                onClick={() => {
                  setMode('join');
                  setError(null);
                }}
                className={`flex-1 py-2 text-xs font-semibold rounded-lg transition-colors cursor-pointer ${
                  mode === 'join' ? 'bg-emerald-400 text-slate-950' : 'text-slate-300'
                }`}
              >
                Join Existing Table
              </button>
            </div>

            {error && (
              <div className="p-3 rounded-xl bg-red-950/70 border border-red-500/40 text-xs text-red-200">
                {error}
              </div>
            )}

            {mode === 'host' ? (
              <div className="space-y-4">
                <div className="space-y-2">
                  <label className="text-xs font-medium text-slate-300 block">
                    Game Ruleset
                  </label>
                  <div className="grid grid-cols-3 gap-2 max-h-40 overflow-y-auto pr-1">
                    {(
                      [
                        {id: 'kachuful', label: 'Kachuful'},
                        {id: 'mindi', label: 'Mindi'},
                        {id: 'chokdi', label: 'Chokdi'},
                        {id: 'teendopaanch', label: '3-2-5'},
                        {id: 'saataath', label: 'Saat-Aath'},
                        {id: 'teenpatti', label: 'Teen Patti'},
                        {id: 'rummy', label: 'Indian Rummy'},
                        {id: 'marriage21', label: '21 Marriage'},
                        {id: 'sattepesatta', label: 'Satte Pe 7'},
                        {id: 'bhabhi', label: 'Bhabhi'},
                        {id: 'gulamchor', label: 'Gulam Chor'},
                        {id: 'courtpiece', label: 'Court Piece'},
                        {id: 'twentynine', label: '29'},
                        {id: 'twentyeight', label: '28'},
                        {id: 'fiftysix', label: '56'},
                        {id: 'hazari', label: 'Hazari'},
                        {id: 'bluff', label: 'Bluff'},
                        {id: 'andarbahar', label: 'Andar Bahar'},
                        {id: 'mangatha', label: 'Mangatha'},
                        {id: 'callbreak', label: 'Call Break'},
                        {id: 'spades', label: 'Spades'},
                        {id: 'hearts', label: 'Hearts'},
                        {id: 'euchre', label: 'Euchre'},
                        {id: 'ginrummy', label: 'Gin Rummy'},
                        {id: 'crazy8s', label: 'Crazy 8s'},
                        {id: 'president', label: 'President'},
                        {id: 'holdem', label: "Hold'em"},
                        {id: 'blackjack', label: '21 Duel'},
                        {id: 'donkey', label: 'Donkey'},
                        {id: 'speed', label: 'Speed'},
                        {id: 'war', label: 'War'},
                        {id: 'slapjack', label: 'Slapjack'},
                        {id: 'uno', label: 'Last Card'},
                        {id: 'gofish', label: 'Go Fish'},
                        {id: 'oldmaid', label: 'Old Maid'},
                        {id: 'thirtyone', label: '31 (Scat)'},
                        {id: 'snap', label: 'Snap!'},
                        {id: 'spoons', label: 'Spoons'},
                        {id: 'chataay', label: 'Chataay'},
                        {id: 'kaaliteeri', label: 'Kaali Teeri'},
                        {id: 'seep', label: 'Seep / Sweep'},
                        {id: 'palace', label: 'Palace'},
                        {id: 'bigtwo', label: 'Big Two'},
                        {id: 'yaniv', label: 'Yaniv'},
                        {id: 'cribbage', label: 'Cribbage'},
                        {id: 'contractrummy', label: 'Contract Rummy'},
                        {id: 'canasta', label: 'Canasta'},
                        {id: 'bidwhist', label: 'Bid Whist'},
                        {id: 'minibridge', label: 'Mini-Bridge'},
                        {id: 'omaha', label: 'Omaha'},
                        {id: 'thoso', label: 'Thoso'},
                        {id: 'chataigrid', label: 'Chatai 8×8'},
                      ] as {id: GameMode; label: string}[]
                    ).map((g) => (
                      <button
                        key={g.id}
                        type="button"
                        onClick={() => {
                          setHostGame(g.id);
                          if (g.id === 'chokdi') {
                            setMaxPlayers((cur) => ([4, 6, 8].includes(cur) ? cur : 4));
                          } else if (g.id === 'mindi' || g.id === 'fiftysix') {
                            setMaxPlayers((cur) => (cur === 4 || cur === 6 ? cur : 4));
                          } else if (maxPlayers === 8) {
                            setMaxPlayers(6);
                          }
                        }}
                        className={`py-2 px-2 text-xs font-semibold rounded-xl border cursor-pointer truncate ${
                          hostGame === g.id
                            ? 'bg-emerald-400 text-slate-950 border-emerald-400'
                            : 'bg-white/5 text-slate-200 border-white/10'
                        }`}
                      >
                        {g.label}
                      </button>
                    ))}
                  </div>
                </div>

                {hostGame !== 'blackjack' && (
                  <div className="space-y-2">
                    <label className="text-xs font-medium text-slate-300 flex items-center gap-1.5">
                      <Users className="w-3.5 h-3.5 text-emerald-400" />
                      Seat Count
                    </label>
                    <div className="flex flex-wrap items-center gap-2">
                      {(hostGame === 'chokdi'
                        ? [4, 6, 8]
                        : hostGame === 'mindi' || hostGame === 'fiftysix'
                          ? [4, 6]
                          : [2, 3, 4, 5, 6]
                      ).map((n) => (
                        <button
                          key={n}
                          type="button"
                          onClick={() => setMaxPlayers(n)}
                          className={`px-3.5 py-2 text-xs font-semibold rounded-lg border tabular-nums cursor-pointer ${
                            maxPlayers === n
                              ? 'bg-white text-slate-950 border-white'
                              : 'bg-white/5 text-slate-200 border-white/10'
                          }`}
                        >
                          {n}P
                        </button>
                      ))}
                    </div>
                  </div>
                )}

                <button
                  type="button"
                  disabled={loading}
                  onClick={handleHostRoom}
                  className="w-full py-3 bg-amber-400 hover:bg-amber-300 text-slate-950 text-sm font-bold rounded-xl inline-flex items-center justify-center gap-2 cursor-pointer"
                >
                  <Wifi className="w-4 h-4" />
                  {loading ? 'Opening Local Broadcast...' : 'Create Wi-Fi Host Table'}
                </button>
              </div>
            ) : (
              <div className="space-y-5">
                <div className="flex items-center gap-2">
                  <input
                    type="text"
                    value={joinCode}
                    onChange={(e) => setJoinCode(e.target.value)}
                    placeholder="Enter code (e.g. WIFI-4821)"
                    className="flex-1 px-3.5 py-2.5 text-sm font-mono uppercase bg-black/30 text-white border border-white/15 rounded-xl focus:outline-none focus:ring-2 focus:ring-emerald-400 placeholder:text-slate-500"
                  />
                  <button
                    type="button"
                    disabled={loading}
                    onClick={() => handleJoinRoom(joinCode)}
                    className="px-5 py-2.5 bg-amber-400 hover:bg-amber-300 text-slate-950 text-sm font-bold rounded-xl cursor-pointer"
                  >
                    Join
                  </button>
                </div>

                <div className="space-y-2">
                  <div className="flex items-center justify-between text-xs text-slate-400">
                    <span>Nearby Discoverable Tables</span>
                    <button
                      type="button"
                      onClick={fetchRooms}
                      className="inline-flex items-center gap-1 text-emerald-300 hover:text-emerald-200 cursor-pointer"
                    >
                      <RefreshCw className="w-3 h-3" />
                      Scan
                    </button>
                  </div>

                  {discoveredRooms.length === 0 ? (
                    <div className="p-4 text-center text-xs text-slate-400 border border-dashed border-white/15 rounded-xl">
                      No open Wi-Fi tables detected yet. Switch to Host to start one.
                    </div>
                  ) : (
                    <div className="divide-y divide-white/10 border border-white/10 rounded-xl bg-black/20">
                      {discoveredRooms.map((r) => (
                        <div
                          key={r.code}
                          className="p-3 flex items-center justify-between text-sm"
                        >
                          <div>
                            <div className="font-mono font-semibold text-white">{r.code}</div>
                            <div className="text-xs text-slate-400">
                              Host: {r.hostName} · {r.players.length}/{r.maxPlayers} seated
                            </div>
                          </div>
                          <button
                            type="button"
                            onClick={() => handleJoinRoom(r.code)}
                            className="px-3.5 py-1.5 bg-emerald-400 text-slate-950 text-xs font-semibold rounded-lg cursor-pointer"
                          >
                            Join
                          </button>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );
}
