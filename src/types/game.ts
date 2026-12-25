export type Suit = 'spades' | 'hearts' | 'diamonds' | 'clubs';
export type Rank = '2' | '3' | '4' | '5' | '6' | '7' | '8' | '9' | '10' | 'J' | 'Q' | 'K' | 'A';

export interface Card {
  id: string;
  suit: Suit;
  rank: Rank;
}

export type GameMode =
  | 'solitaire'
  | 'callbreak'
  | 'spades'
  | 'hearts'
  | 'crazy8s'
  | 'blackjack'
  | 'kachuful'
  | 'mindi'
  | 'teendopaanch'
  | 'courtpiece'
  | 'twentynine'
  | 'teenpatti'
  | 'rummy'
  | 'sattepesatta'
  | 'bhabhi'
  | 'bluff'
  | 'andarbahar'
  | 'spider'
  | 'freecell'
  | 'pyramid'
  | 'holdem'
  | 'baccarat'
  | 'videopoker'
  | 'ginrummy'
  | 'president'
  | 'euchre'
  | 'donkey'
  | 'speed'
  | 'war'
  | 'slapjack'
  | 'uno'
  | 'tripeaks'
  | 'gofish'
  | 'oldmaid'
  | 'snap'
  | 'thirtyone'
  | 'golf'
  | 'memory'
  | 'highlow'
  | 'spoons'
  | 'saataath'
  | 'twentyeight'
  | 'fiftysix'
  | 'hazari'
  | 'gulamchor'
  | 'marriage21'
  | 'mangatha'
  | 'chokdi'
  | 'chataay'
  | 'kaaliteeri'
  | 'seep'
  | 'sevenupdown'
  | 'palace'
  | 'bigtwo'
  | 'yaniv'
  | 'cribbage'
  | 'contractrummy'
  | 'canasta'
  | 'bidwhist'
  | 'minibridge'
  | 'threecardpoker'
  | 'omaha'
  | 'thoso'
  | 'chataigrid';

export type GameCategory =
  | 'all'
  | 'favorites'
  | 'trick'
  | 'shedding'
  | 'party'
  | 'casino'
  | 'solo';
export type SeatTier = 'solo_2p' | 'table_3_4p' | 'party_5_plus';
export type OrientationGroup = 'all' | SeatTier;
export type OpponentId = 'byte';
export type CharacterId = 'card_kid' | 'fouji' | 'kano' | 'vm' | 'munnabhai' | 'jesal' | OpponentId;

export type PlayStyle = 'offline_ai' | 'wifi_local' | 'async';
export type AIDifficulty = 'casual' | 'tactical' | 'grandmaster';
export type OrientationMode = 'auto' | 'portrait' | 'landscape';
export type ActiveTab = 'lobby' | 'opponents' | 'table' | 'customize' | 'leaderboard' | 'kotlin';

export type CardBackStyle = 'emerald_filigree' | 'obsidian_bauhaus' | 'linen_minimal' | 'crimson_arch';
export type CardFaceStyle = 'ivory' | 'porcelain' | 'night_slate' | 'four_color';
export type FeltTheme = 'emerald' | 'navy' | 'slate' | 'mahogany';
export type RoomTheme = 'mahogany_parlor' | 'royal_vip' | 'heritage_teak' | 'midnight_suite';

export type TableSpeed = 'relaxed' | 'normal' | 'fast';
export type TurnTimerDuration = 10 | 15 | 20 | 30;

export interface UnoTwistSettings {
  stacking: boolean;
  swapHands: boolean;
  shuffleHands: boolean;
  sevenZero: boolean;
  wildPlus6: boolean;
  skipEveryone: boolean;
}

export type SpiderSuits = 1 | 2 | 4;

export interface PerGameSettings {
  tableSpeed?: TableSpeed;
  pauseOnAction?: boolean;
  turnTimerEnabled?: boolean;
  turnTimerSeconds?: TurnTimerDuration;
  unoTwists?: Partial<UnoTwistSettings>;
  spiderSuits?: SpiderSuits;
}

export interface DeckCustomization {
  cardBack: CardBackStyle;
  cardFace: CardFaceStyle;
  feltTheme: FeltTheme;
  roomTheme: RoomTheme;
  largeIndex: boolean;
  roundedCorners: 'sharp' | 'classic';
  hapticsEnabled: boolean;
  soundEnabled: boolean;
  aiBanterEnabled: boolean;
  tableSpeed: TableSpeed;
  pauseOnAction: boolean;
  turnTimerEnabled: boolean;
  turnTimerSeconds: TurnTimerDuration;
  perGameSettings?: Partial<Record<GameMode, PerGameSettings>>;
}

export interface CharacterPlayStats {
  played: number;
  wins: number;
  losses?: number;
  draws?: number;
  currentStreak?: number;
  bestStreak?: number;
  strategyPlayed?: number;
  strategyWins?: number;
  memoryPlayed?: number;
  memoryWins?: number;
  bluffPlayed?: number;
  bluffWins?: number;
  totalTurnMs?: number;
  turnCount?: number;
}

export interface MatchStatsMeta {
  isDraw?: boolean;
  turnMsTotal?: number;
  turnCount?: number;
}

export interface PlayerProfile {
  id: string;
  name: string;
  elo: number;
  wins: number;
  matchesPlayed: number;
  winStreak: number;
  bestStreak: number;
  chips: number;
  favoriteGame: GameMode;
  favoriteGames: GameMode[];
  selectedOpponent: OpponentId;
  selectedCharacter: CharacterId;
  characterStats?: Partial<Record<CharacterId, CharacterPlayStats>>;
  notificationsEnabled: boolean;
}

export interface AsyncMatch {
  id: string;
  gameMode: GameMode;
  opponentName: string;
  difficulty: AIDifficulty;
  yourScore: number;
  opponentScore: number;
  roundNumber: number;
  isYourTurn: boolean;
  lastMoveSummary: string;
  updatedAt: number;
}

export interface RoomPlayer {
  id: string;
  name: string;
  avatarId: CharacterId;
  mood: 'idle' | 'happy' | 'think' | 'shock';
  isHost: boolean;
  isBot: boolean;
  ready: boolean;
}

export interface ChatMessage {
  id: string;
  sender: string;
  text: string;
  timestamp: number;
}

export interface WifiRoom {
  code: string;
  hostName: string;
  gameMode: GameMode;
  maxPlayers: number;
  status: 'waiting' | 'playing';
  players: RoomPlayer[];
  messages: ChatMessage[];
  sharedState: unknown | null;
  updatedAt: number;
}

export interface LeaderboardEntry {
  id: string;
  name: string;
  elo: number;
  wins: number;
  matches: number;
  favoriteGame: GameMode;
  region: string;
}

export interface TurnNotificationToast {
  id: string;
  title: string;
  body: string;
  matchId?: string;
}
