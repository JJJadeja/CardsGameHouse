import type {CharacterId, CharacterPlayStats, GameMode} from '../types/game';

export interface CharacterSkillStat {
  label: string;
  percent: number;
}

export interface CharacterInfoProfile {
  id: CharacterId;
  name: string;
  role: string;
  nickname: string;
  playStyle: string;
  signatureTrait: string;
  luckyCard: {
    rank: string;
    suit: string;
    isRed: boolean;
    label: string;
  };
  favoriteGames: {mode: GameMode; label: string; isSolo: boolean}[];
  skills: CharacterSkillStat[];
  accentColor: string;
  detailed?: boolean;
}

export const CHARACTER_INFO_PROFILES: Record<CharacterId, CharacterInfoProfile> = {
  card_kid: {
    id: 'card_kid',
    name: 'JJ',
    role: 'Master of Every Game',
    nickname: 'JD the Grandmaster',
    playStyle: 'Master · Calm & Calculated',
    signatureTrait: 'Always tracks every 10 & trump card',
    luckyCard: {rank: 'Q', suit: '♥', isRed: true, label: 'Queen of Hearts'},
    favoriteGames: [
      {mode: 'mindi', label: 'Mindi', isSolo: false},
      {mode: 'thoso', label: 'Thoso', isSolo: false},
      {mode: 'solitaire', label: 'Solitaire', isSolo: true},
      {mode: 'spider', label: 'Spider', isSolo: true},
    ],
    skills: [
      {label: 'Strategy', percent: 100},
      {label: 'Memory', percent: 100},
      {label: 'Bluff', percent: 45},
      {label: 'Speed', percent: 65},
    ],
    accentColor: '#EED27E',
    detailed: true,
  },
  fouji: {
    id: 'fouji',
    name: 'Exmen',
    role: 'Retired Army Veteran',
    nickname: 'The Ex-Army Man',
    playStyle: 'Fun Player · Instinct First',
    signatureTrait: 'Plays purely for fun — no overthinking, pure gut instinct',
    luckyCard: {rank: 'A', suit: '♥', isRed: true, label: 'Ace of Hearts'},
    favoriteGames: [
      {mode: 'rummy', label: 'Rummy', isSolo: false},
      {mode: 'teenpatti', label: 'Teen Patti', isSolo: false},
      {mode: 'chataigrid', label: 'Chatai', isSolo: false},
      {mode: 'bhabhi', label: 'Bhabhi', isSolo: false},
      {mode: 'thoso', label: 'Thoso', isSolo: false},
    ],
    skills: [
      {label: 'Strategy', percent: 70},
      {label: 'Memory', percent: 68},
      {label: 'Bluff', percent: 60},
      {label: 'Speed', percent: 95},
    ],
    accentColor: '#4ADE80',
    detailed: true,
  },
  kano: {
    id: 'kano',
    name: 'Kano',
    role: 'Data Master',
    nickname: 'The Data Mind',
    playStyle: 'Thinker · Light Bluffer',
    signatureTrait: 'Reads every odds & card pattern before acting',
    luckyCard: {rank: 'A', suit: '♠', isRed: false, label: 'Ace of Spades'},
    favoriteGames: [
      {mode: 'mindi', label: 'Mindi', isSolo: false},
      {mode: 'rummy', label: 'Rummy', isSolo: false},
      {mode: 'teenpatti', label: 'Teen Patti', isSolo: false},
    ],
    skills: [
      {label: 'Strategy', percent: 92},
      {label: 'Memory', percent: 95},
      {label: 'Bluff', percent: 55},
      {label: 'Speed', percent: 60},
    ],
    accentColor: '#93C5FD',
    detailed: true,
  },
  vm: {
    id: 'vm',
    name: 'VM',
    role: 'The Landlord',
    nickname: 'The Landlord',
    playStyle: 'Pure Strategist · Smooth Bluffer',
    signatureTrait: 'Takes his time, then traps the table with pure strategy',
    luckyCard: {rank: 'J', suit: '♥', isRed: true, label: 'Jack of Hearts'},
    favoriteGames: [
      {mode: 'rummy', label: 'Rummy', isSolo: false},
      {mode: 'teenpatti', label: 'Teen Patti', isSolo: false},
    ],
    skills: [
      {label: 'Strategy', percent: 96},
      {label: 'Memory', percent: 82},
      {label: 'Bluff', percent: 85},
      {label: 'Speed', percent: 40},
    ],
    accentColor: '#CBD5E1',
    detailed: true,
  },
  munnabhai: {
    id: 'munnabhai',
    name: 'Munnabhai',
    role: 'Bank Accountant · Mindi Master',
    nickname: 'Bhandi',
    playStyle: 'Calculator · Master Bluffer',
    signatureTrait: 'Master of Mindi — calculates every card & bluffs the bank',
    luckyCard: {rank: '10', suit: '♥', isRed: true, label: 'Ten of Hearts (Mindi)'},
    favoriteGames: [
      {mode: 'mindi', label: 'Mindi', isSolo: false},
      {mode: 'rummy', label: 'Rummy', isSolo: false},
      {mode: 'teenpatti', label: 'Teen Patti', isSolo: false},
      {mode: 'chokdi', label: 'Chokdi', isSolo: false},
    ],
    skills: [
      {label: 'Strategy', percent: 96},
      {label: 'Memory', percent: 94},
      {label: 'Bluff', percent: 98},
      {label: 'Speed', percent: 62},
    ],
    accentColor: '#F87171',
    detailed: true,
  },
  felix: {
    id: 'felix',
    name: 'Felix',
    role: 'Clubhouse Cat',
    nickname: 'Smooth Paws',
    playStyle: 'Casual · Playful',
    signatureTrait: 'Profile details coming soon',
    luckyCard: {rank: '9', suit: '♥', isRed: true, label: 'Nine of Hearts'},
    favoriteGames: [],
    skills: [],
    accentColor: '#F43F5E',
  },
  byte: {
    id: 'byte',
    name: 'Byte',
    role: 'Tactical Bot',
    nickname: 'Tactical Bot',
    playStyle: 'Analytical · Precise',
    signatureTrait: 'Profile details coming soon',
    luckyCard: {rank: '10', suit: '♠', isRed: false, label: 'Ten of Spades'},
    favoriteGames: [],
    skills: [],
    accentColor: '#38BDF8',
  },
  squawk: {
    id: 'squawk',
    name: 'Capt. Squawk',
    role: 'Trickster Parrot',
    nickname: 'Sky Trickster',
    playStyle: 'Tactical · Unpredictable',
    signatureTrait: 'Profile details coming soon',
    luckyCard: {rank: 'Q', suit: '♠', isRed: false, label: 'Queen of Spades'},
    favoriteGames: [],
    skills: [],
    accentColor: '#F59E0B',
  },
  hoot: {
    id: 'hoot',
    name: 'Prof. Hoot',
    role: 'Grandmaster Owl',
    nickname: 'Night Scholar',
    playStyle: 'Grandmaster · Sharp',
    signatureTrait: 'Profile details coming soon',
    luckyCard: {rank: 'K', suit: '♣', isRed: false, label: 'King of Clubs'},
    favoriteGames: [],
    skills: [],
    accentColor: '#C9A44C',
  },
};

/**
 * Returns character IDs whose favorite games include `mode`, excluding `playerCharacterId`
 * so the player never faces themselves as an opponent.
 */
export function getFavoriteGameRivals(
  mode: GameMode,
  playerCharacterId: CharacterId,
): CharacterId[] {
  return (Object.values(CHARACTER_INFO_PROFILES) as CharacterInfoProfile[])
    .filter(
      (profile) =>
        profile.id !== playerCharacterId &&
        profile.favoriteGames.some((g) => !g.isSolo && g.mode === mode),
    )
    .map((profile) => profile.id);
}

export const MIN_CALIBRATION_MATCHES = 3;

const MEMORY_MODES: ReadonlySet<GameMode> = new Set<GameMode>([
  'mindi', 'solitaire', 'spider', 'freecell', 'pyramid', 'tripeaks', 'memory',
  'golf', 'gofish', 'oldmaid', 'gulamchor', 'chokdi', 'chataigrid', 'chataay',
  'seep', 'courtpiece', 'twentyeight', 'twentynine', 'fiftysix', 'teendopaanch',
  'kachuful', 'spades', 'hearts', 'callbreak', 'euchre', 'bidwhist', 'minibridge',
  'kaaliteeri', 'hazari', 'cribbage', 'marriage21',
]);

const BLUFF_MODES: ReadonlySet<GameMode> = new Set<GameMode>([
  'thoso', 'bhabhi', 'bluff', 'donkey', 'teenpatti', 'holdem', 'omaha',
  'threecardpoker', 'sattepesatta', 'saataath', 'crazy8s', 'uno', 'president',
  'bigtwo', 'palace', 'yaniv', 'rummy', 'ginrummy', 'contractrummy', 'canasta',
]);

export function isMemoryGameMode(mode: GameMode): boolean {
  return MEMORY_MODES.has(mode);
}

export function isBluffGameMode(mode: GameMode): boolean {
  return BLUFF_MODES.has(mode);
}

export interface NormalizedCharacterStats {
  played: number;
  wins: number;
  losses: number;
  draws: number;
  currentStreak: number;
  bestStreak: number;
  strategyPlayed: number;
  strategyWins: number;
  memoryPlayed: number;
  memoryWins: number;
  bluffPlayed: number;
  bluffWins: number;
  totalTurnMs: number;
  turnCount: number;
  winRate: number;
  avgTurnSeconds: number | null;
}

export function normalizeCharacterStats(raw?: CharacterPlayStats): NormalizedCharacterStats {
  const played = Math.max(0, raw?.played ?? 0);
  const wins = Math.min(played, Math.max(0, raw?.wins ?? 0));
  const draws = Math.min(Math.max(0, played - wins), Math.max(0, raw?.draws ?? 0));
  const losses =
    raw?.losses !== undefined
      ? Math.max(0, raw.losses)
      : Math.max(0, played - wins - draws);
  const currentStreak = Math.max(0, raw?.currentStreak ?? 0);
  const bestStreak = Math.max(currentStreak, raw?.bestStreak ?? 0);
  const strategyPlayed = raw?.strategyPlayed !== undefined ? Math.max(0, raw.strategyPlayed) : played;
  const strategyWins = raw?.strategyWins !== undefined ? Math.min(strategyPlayed, Math.max(0, raw.strategyWins)) : wins;
  const memoryPlayed = Math.max(0, raw?.memoryPlayed ?? 0);
  const memoryWins = Math.min(memoryPlayed, Math.max(0, raw?.memoryWins ?? 0));
  const bluffPlayed = Math.max(0, raw?.bluffPlayed ?? 0);
  const bluffWins = Math.min(bluffPlayed, Math.max(0, raw?.bluffWins ?? 0));
  const totalTurnMs = Math.max(0, raw?.totalTurnMs ?? 0);
  const turnCount = Math.max(0, raw?.turnCount ?? 0);
  const winRate = played > 0 ? Math.round((wins / played) * 100) : 0;
  const avgTurnSeconds = turnCount > 0 ? totalTurnMs / turnCount / 1000 : null;
  return {
    played,
    wins,
    losses,
    draws,
    currentStreak,
    bestStreak,
    strategyPlayed,
    strategyWins,
    memoryPlayed,
    memoryWins,
    bluffPlayed,
    bluffWins,
    totalTurnMs,
    turnCount,
    winRate,
    avgTurnSeconds,
  };
}

export interface LiveSkillStat {
  label: string;
  percent: number | null;
  detail: string;
}

export function computeLiveSkills(stats: NormalizedCharacterStats): LiveSkillStat[] {
  const strategyPercent =
    stats.strategyPlayed > 0
      ? Math.min(100, Math.max(0, Math.round(stats.winRate * 0.85 + Math.min(15, stats.bestStreak * 3))))
      : null;

  const memoryPercent =
    stats.memoryPlayed > 0
      ? Math.min(100, Math.max(0, Math.round((stats.memoryWins / stats.memoryPlayed) * 100)))
      : null;

  const bluffPercent =
    stats.bluffPlayed > 0
      ? Math.min(100, Math.max(0, Math.round((stats.bluffWins / stats.bluffPlayed) * 100)))
      : null;

  let speedPercent: number | null = null;
  if (stats.avgTurnSeconds !== null) {
    const s = stats.avgTurnSeconds;
    if (s <= 1.5) speedPercent = 100;
    else if (s <= 8.5) speedPercent = Math.round(100 - ((s - 1.5) / 7.0) * 75);
    else speedPercent = Math.max(15, Math.round(25 - (s - 8.5) * 2));
  }

  return [
    {
      label: 'Strategy',
      percent: strategyPercent,
      detail: stats.strategyPlayed > 0 ? `${stats.strategyWins}/${stats.strategyPlayed} W` : 'Play any game',
    },
    {
      label: 'Memory',
      percent: memoryPercent,
      detail: stats.memoryPlayed > 0 ? `${stats.memoryWins}/${stats.memoryPlayed} W` : 'Play trick / solo',
    },
    {
      label: 'Bluff',
      percent: bluffPercent,
      detail: stats.bluffPlayed > 0 ? `${stats.bluffWins}/${stats.bluffPlayed} W` : 'Play bluff / shed',
    },
    {
      label: 'Speed',
      percent: speedPercent,
      detail: stats.avgTurnSeconds !== null ? `${stats.avgTurnSeconds.toFixed(1)}s / move` : 'No moves yet',
    },
  ];
}

