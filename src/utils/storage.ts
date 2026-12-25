import type {
  AsyncMatch,
  CharacterId,
  DeckCustomization,
  GameMode,
  PerGameSettings,
  PlayerProfile,
  TableSpeed,
  TurnTimerDuration,
  UnoTwistSettings,
} from '../types/game';

const VALID_CHARACTER_IDS: ReadonlySet<string> = new Set<CharacterId>([
  'card_kid',
  'fouji',
  'kano',
  'vm',
  'munnabhai',
  'jesal',
  'byte',
]);

const PROFILE_KEY = 'deckhouse_profile_v2';
const CUSTOMIZATION_KEY = 'deckhouse_customization_v1';
const ASYNC_MATCHES_KEY = 'deckhouse_async_matches_v1';

export const DEFAULT_UNO_TWISTS: UnoTwistSettings = {
  stacking: false,
  swapHands: false,
  shuffleHands: false,
  sevenZero: false,
  wildPlus6: false,
  skipEveryone: false,
};

export const DEFAULT_CUSTOMIZATION: DeckCustomization = {
  cardBack: 'emerald_filigree',
  cardFace: 'ivory',
  feltTheme: 'emerald',
  roomTheme: 'mahogany_parlor',
  largeIndex: false,
  roundedCorners: 'classic',
  hapticsEnabled: true,
  soundEnabled: true,
  aiBanterEnabled: true,
  tableSpeed: 'normal',
  pauseOnAction: true,
  turnTimerEnabled: false,
  turnTimerSeconds: 20,
  perGameSettings: {},
};

export function getEffectiveGameSettings(
  customization: DeckCustomization,
  mode: GameMode,
): {
  tableSpeed: TableSpeed;
  pauseOnAction: boolean;
  turnTimerEnabled: boolean;
  turnTimerSeconds: TurnTimerDuration;
  unoTwists: UnoTwistSettings;
  hasOverride: boolean;
} {
  const ov: PerGameSettings | undefined = customization.perGameSettings?.[mode];
  return {
    tableSpeed: ov?.tableSpeed ?? customization.tableSpeed ?? 'normal',
    pauseOnAction: ov?.pauseOnAction ?? customization.pauseOnAction ?? true,
    turnTimerEnabled: ov?.turnTimerEnabled ?? customization.turnTimerEnabled ?? false,
    turnTimerSeconds: ov?.turnTimerSeconds ?? customization.turnTimerSeconds ?? 20,
    unoTwists: {...DEFAULT_UNO_TWISTS, ...(ov?.unoTwists ?? {})},
    hasOverride: Boolean(ov && Object.keys(ov).length > 0),
  };
}

export function getEffectiveUnoTwists(customization?: DeckCustomization): UnoTwistSettings {
  return {
    ...DEFAULT_UNO_TWISTS,
    ...(customization?.perGameSettings?.uno?.unoTwists ?? {}),
  };
}

export function getEffectiveSpiderSuits(customization?: DeckCustomization): 1 | 2 | 4 {
  const s = customization?.perGameSettings?.spider?.spiderSuits;
  return s === 1 || s === 2 || s === 4 ? s : 2;
}

export function createDefaultProfile(): PlayerProfile {
  return {
    id: `player-${Math.random().toString(36).slice(2, 8)}`,
    name: 'Player 01',
    elo: 1420,
    wins: 14,
    matchesPlayed: 22,
    winStreak: 2,
    bestStreak: 5,
    chips: 1200,
    favoriteGame: 'spades',
    favoriteGames: ['solitaire', 'spades'],
    selectedOpponent: 'byte',
    selectedCharacter: 'card_kid',
    notificationsEnabled: false,
  };
}

export function createDefaultAsyncMatches(): AsyncMatch[] {
  const now = Date.now();
  return [
    {
      id: 'async-1',
      gameMode: 'spades',
      opponentName: 'JJ (Grandmaster)',
      difficulty: 'grandmaster',
      yourScore: 6,
      opponentScore: 5,
      roundNumber: 12,
      isYourTurn: true,
      lastMoveSummary: 'JJ led Queen of Hearts (Trump: Spades)',
      updatedAt: now - 1000 * 60 * 8,
    },
    {
      id: 'async-2',
      gameMode: 'crazy8s',
      opponentName: 'Kano & Byte',
      difficulty: 'tactical',
      yourScore: 2,
      opponentScore: 4,
      roundNumber: 3,
      isYourTurn: false,
      lastMoveSummary: 'Waiting on Byte to match Diamonds',
      updatedAt: now - 1000 * 60 * 35,
    },
  ];
}

export function loadProfile(): PlayerProfile {
  try {
    const raw = localStorage.getItem(PROFILE_KEY);
    if (!raw) {
      const created = createDefaultProfile();
      saveProfile(created);
      return created;
    }
    const merged = {...createDefaultProfile(), ...JSON.parse(raw)} as PlayerProfile;
    const safeCharacter: CharacterId = VALID_CHARACTER_IDS.has(merged.selectedCharacter)
      ? merged.selectedCharacter
      : 'card_kid';
    return {
      ...merged,
      selectedCharacter: safeCharacter,
      selectedOpponent: 'byte',
    };
  } catch {
    return createDefaultProfile();
  }
}

export function saveProfile(profile: PlayerProfile): void {
  try {
    localStorage.setItem(PROFILE_KEY, JSON.stringify(profile));
  } catch {
    // Ignore
  }
}

export function loadCustomization(): DeckCustomization {
  try {
    const raw = localStorage.getItem(CUSTOMIZATION_KEY);
    if (!raw) return DEFAULT_CUSTOMIZATION;
    return {...DEFAULT_CUSTOMIZATION, ...JSON.parse(raw)};
  } catch {
    return DEFAULT_CUSTOMIZATION;
  }
}

export function saveCustomization(config: DeckCustomization): void {
  try {
    localStorage.setItem(CUSTOMIZATION_KEY, JSON.stringify(config));
  } catch {
    // Ignore
  }
}

export function loadAsyncMatches(): AsyncMatch[] {
  try {
    const raw = localStorage.getItem(ASYNC_MATCHES_KEY);
    if (!raw) {
      const defaults = createDefaultAsyncMatches();
      saveAsyncMatches(defaults);
      return defaults;
    }
    return JSON.parse(raw);
  } catch {
    return createDefaultAsyncMatches();
  }
}

export function saveAsyncMatches(matches: AsyncMatch[]): void {
  try {
    localStorage.setItem(ASYNC_MATCHES_KEY, JSON.stringify(matches));
  } catch {
    // Ignore
  }
}
