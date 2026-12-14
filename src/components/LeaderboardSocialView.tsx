import {ArrowLeft, Send} from 'lucide-react';
import {useEffect, useState} from 'react';
import {GAME_LABEL_MAP} from '../engine/gujaratRules';
import type {ChatMessage, GameMode, LeaderboardEntry, PlayerProfile} from '../types/game';

interface LeaderboardSocialViewProps {
  profile: PlayerProfile;
  onBackToLobby?: () => void;
}

export function LeaderboardSocialView({profile, onBackToLobby}: LeaderboardSocialViewProps) {
  const [entries, setEntries] = useState<LeaderboardEntry[]>([]);
  const [filterGame, setFilterGame] = useState<'all' | GameMode>('all');
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>([]);
  const [chatInput, setChatInput] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    const loadData = async () => {
      try {
        await fetch('/api/leaderboard', {
          method: 'POST',
          headers: {'Content-Type': 'application/json'},
          body: JSON.stringify({
            id: profile.id,
            name: profile.name,
            elo: profile.elo,
            wins: profile.wins,
            matches: profile.matchesPlayed,
            favoriteGame: profile.favoriteGame,
          }),
        });

        const [lbRes, chatRes] = await Promise.all([
          fetch('/api/leaderboard'),
          fetch('/api/chat'),
        ]);
        if (!active) return;
        if (lbRes.ok) {
          const lbData = await lbRes.json();
          setEntries(lbData.entries ?? []);
        }
        if (chatRes.ok) {
          const cData = await chatRes.json();
          setChatMessages(cData.messages ?? []);
        }
      } catch {
        if (active) {
          setEntries([
            {
              id: profile.id,
              name: profile.name,
              elo: profile.elo,
              wins: profile.wins,
              matches: profile.matchesPlayed,
              favoriteGame: profile.favoriteGame,
              region: 'OFFLINE',
            },
          ]);
        }
      } finally {
        if (active) setLoading(false);
      }
    };
    loadData();
    return () => {
      active = false;
    };
  }, [profile]);

  const filteredEntries =
    filterGame === 'all' ? entries : entries.filter((e) => e.favoriteGame === filterGame);

  const handleSendChat = async (e: React.FormEvent) => {
    e.preventDefault();
    const text = chatInput.trim();
    if (!text) return;
    setChatInput('');
    const optimistic: ChatMessage = {
      id: `local-${Date.now()}`,
      sender: profile.name,
      text,
      timestamp: Date.now(),
    };
    setChatMessages((prev) => [...prev, optimistic]);
    try {
      const res = await fetch('/api/chat', {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({sender: profile.name, text}),
      });
      if (res.ok) {
        const data = await res.json();
        setChatMessages(data.messages ?? []);
      }
    } catch {
      // Keep optimistic offline message
    }
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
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
            <h1 className="font-display text-2xl sm:text-3xl font-bold text-white">
              Leaderboards & Clubhouse
            </h1>
            <p className="text-sm text-slate-400 mt-1">
              Competitive ELO standings updated from offline and Wi-Fi matches.
            </p>
          </div>
        </div>

        <div className="inline-flex flex-wrap p-1 bg-[#131E1A] border border-white/10 rounded-xl self-start">
          {(
            [
              {id: 'all', label: 'All'},
              {id: 'kachuful', label: 'Kachuful'},
              {id: 'mindi', label: 'Mindi'},
              {id: 'teenpatti', label: 'Teen Patti'},
              {id: 'rummy', label: 'Rummy'},
              {id: 'holdem', label: "Hold'em"},
              {id: 'callbreak', label: 'Call Break'},
              {id: 'spades', label: 'Spades'},
            ] as {id: 'all' | GameMode; label: string}[]
          ).map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => setFilterGame(tab.id)}
              className={`px-3 py-1.5 text-xs font-semibold rounded-lg transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                filterGame === tab.id
                  ? 'bg-[#EED27E] text-[#1A1306]'
                  : 'text-slate-300 hover:text-white'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Leaderboard Table */}
        <div className="lg:col-span-7 bg-[#131E1A] border border-white/10 rounded-2xl overflow-hidden">
          <div className="px-6 py-4 border-b border-white/10 flex items-center justify-between">
            <h2 className="font-semibold text-white text-sm">Ranked Standings</h2>
            <span className="text-xs text-slate-400 tabular-nums">
              {filteredEntries.length} Players
            </span>
          </div>

          {loading ? (
            <div className="p-8 text-center text-sm text-slate-400">Loading standings...</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-white/10 text-xs text-slate-400">
                    <th className="py-3 px-6 font-medium">Rank</th>
                    <th className="py-3 px-4 font-medium">Player</th>
                    <th className="py-3 px-4 font-medium">Primary Mode</th>
                    <th className="py-3 px-4 font-medium text-right">Wins</th>
                    <th className="py-3 px-6 font-medium text-right">ELO</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-white/5">
                  {filteredEntries.map((entry, idx) => {
                    const isSelf = entry.id === profile.id;
                    return (
                      <tr
                        key={entry.id}
                        className={isSelf ? 'bg-emerald-950/60 font-medium' : 'hover:bg-white/5'}
                      >
                        <td className="py-3.5 px-6 tabular-nums text-slate-400">#{idx + 1}</td>
                        <td className="py-3.5 px-4 text-white">
                          {entry.name} {isSelf ? '(You)' : ''}
                        </td>
                        <td className="py-3.5 px-4 text-slate-300">
                          {GAME_LABEL_MAP[entry.favoriteGame] ?? entry.favoriteGame}
                        </td>
                        <td className="py-3.5 px-4 text-right tabular-nums text-slate-300">
                          {entry.wins}/{entry.matches}
                        </td>
                        <td className="py-3.5 px-6 text-right tabular-nums font-semibold text-amber-400">
                          {entry.elo}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </div>

        {/* Global Social Chat */}
        <div className="lg:col-span-5 bg-[#131E1A] border border-white/10 rounded-2xl flex flex-col h-[460px]">
          <div className="px-6 py-4 border-b border-white/10">
            <h2 className="font-semibold text-white text-sm">Clubhouse Chat</h2>
            <p className="text-xs text-slate-400 mt-0.5">
              Coordinate Wi-Fi tables and discuss strategy.
            </p>
          </div>

          <div className="flex-1 overflow-y-auto p-5 space-y-3.5">
            {chatMessages.map((msg) => {
              const isMe = msg.sender === profile.name;
              return (
                <div key={msg.id} className="space-y-1">
                  <div className="flex items-center justify-between text-xs">
                    <span className={isMe ? 'font-semibold text-emerald-400' : 'font-medium text-slate-200'}>
                      {msg.sender}
                    </span>
                    <span className="text-slate-500 tabular-nums">
                      {new Date(msg.timestamp).toLocaleTimeString([], {
                        hour: '2-digit',
                        minute: '2-digit',
                      })}
                    </span>
                  </div>
                  <div
                    className={`text-sm rounded-xl px-3.5 py-2.5 border ${
                      isMe
                        ? 'bg-emerald-950/70 border-emerald-800/70 text-white'
                        : 'bg-white/5 border-white/10 text-slate-200'
                    }`}
                  >
                    {msg.text}
                  </div>
                </div>
              );
            })}
          </div>

          <form onSubmit={handleSendChat} className="p-4 border-t border-white/10 flex items-center gap-2">
            <input
              type="text"
              value={chatInput}
              onChange={(e) => setChatInput(e.target.value)}
              placeholder="Write a message..."
              className="flex-1 px-3.5 py-2.5 text-sm bg-black/30 text-white border border-white/15 rounded-xl focus:outline-none focus:ring-2 focus:ring-emerald-500 placeholder:text-slate-500"
            />
            <button
              type="submit"
              aria-label="Post clubhouse message"
              className="p-2.5 bg-emerald-400 hover:bg-emerald-300 text-slate-950 rounded-xl cursor-pointer"
            >
              <Send className="w-4 h-4" />
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
