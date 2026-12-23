import type {ToonMood} from '../components/AnimatedToonCharacter';
import type {CharacterId, GameMode, SeatTier} from '../types/game';

export type CharacterReactionCallback = (
  mood: ToonMood,
  speechText?: string,
  rivalLine?: string,
  rivalMood?: ToonMood,
  targetSeatIndex?: number,
) => void;

export type GameReactionEvent =
  | 'idle'
  | 'turn_hesitate'
  | 'inspect'
  | 'win'
  | 'lose'
  | 'shock_hit'
  | 'victory'
  | 'defeat';

export const CHARACTER_EVENT_LINES: Record<CharacterId, Record<GameReactionEvent, string>> = {
  card_kid: {
    idle: 'Deal me in!',
    turn_hesitate: 'Hmm... my move!',
    inspect: 'Checking this card...',
    win: 'What a hand!',
    lose: 'Whoa, tough trick!',
    shock_hit: 'Whoa, no way!',
    victory: 'Clubhouse victory!',
    defeat: 'Rematch next deal!',
  },
  fouji: {
    idle: 'Jai Hind! Deal me in.',
    turn_hesitate: 'Locking in my strategy...',
    inspect: 'Scouting this card...',
    win: 'Mission accomplished!',
    lose: 'Tactical setback!',
    shock_hit: 'Hold the line! What a play!',
    victory: 'Command victory on felt!',
    defeat: 'Regrouping for next hand!',
  },
  kano: {
    idle: 'Cool hand, deal me in.',
    turn_hesitate: 'Reading the tells...',
    inspect: 'Checking this play...',
    win: 'Smooth sweep!',
    lose: 'Nice counter there.',
    shock_hit: 'Whoa, sharp play!',
    victory: 'Coolest hand at the table!',
    defeat: 'Next round is mine.',
  },
  vm: {
    idle: 'Steady hand, deal me in.',
    turn_hesitate: 'Spotting the pattern...',
    inspect: 'Checking the odds...',
    win: 'Clean read, well won!',
    lose: 'Good move there.',
    shock_hit: 'Arre! What a twist!',
    victory: 'Experience wins the table!',
    defeat: 'Well played — deal again.',
  },
  munnabhai: {
    idle: 'Bole toh, deal me in!',
    turn_hesitate: 'Hisaab laga raha hoon...',
    inspect: 'Ek minute boss...',
    win: 'Jadoo ki jhappi! Nice hand!',
    lose: 'Koi baat nahi, next round!',
    shock_hit: 'Arre bhai! Kya chaal hai!',
    victory: 'Radiant win at the table!',
    defeat: 'Rematch pakka hai boss!',
  },
  felix: {
    idle: 'Purr-fectly chill.',
    turn_hesitate: 'Which paw plays next...',
    inspect: 'Sniffing out a play...',
    win: 'Purr-fect scoop!',
    lose: 'Hiss! Slipped away!',
    shock_hit: 'Yowl! Watch the claws!',
    victory: 'Cat-like reflexes!',
    defeat: 'Napping till rematch!',
  },
  byte: {
    idle: 'Systems nominal.',
    turn_hesitate: 'Calculating odds...',
    inspect: 'Scanning card value...',
    win: 'Optimal play executed!',
    lose: 'Recalculating threat...',
    shock_hit: 'ALERT! Penalty detected!',
    victory: 'Win condition: 100%!',
    defeat: 'Rebooting strategy!',
  },
  squawk: {
    idle: 'Steady as she goes.',
    turn_hesitate: 'Plotting the next move...',
    inspect: 'Eyeing the deck...',
    win: 'Plundered that pot!',
    lose: 'Blimey! Rough tide!',
    shock_hit: 'Squawk! Broadside hit!',
    victory: 'Captain of the felt!',
    defeat: 'All hands for rematch!',
  },
  hoot: {
    idle: 'Observing the table.',
    turn_hesitate: 'Counting remaining cards...',
    inspect: 'Studying the rank...',
    win: 'Textbook squeeze!',
    lose: 'Hoo... unexpected play!',
    shock_hit: 'My spectacles! What a card!',
    victory: 'Grandmaster precision!',
    defeat: 'Wisdom grows next hand.',
  },
};

export function getCharacterLine(characterId: CharacterId, event: GameReactionEvent): string {
  return CHARACTER_EVENT_LINES[characterId]?.[event] ?? CHARACTER_EVENT_LINES.card_kid[event];
}

export interface GameSeatSpec {
  minPlayers: number;
  maxPlayers: number;
  defaultPlayers: number;
  seatTier: SeatTier;
  allowedCounts?: number[];
}

export const GAME_SEAT_SPECS: Record<GameMode, GameSeatSpec> = {
  // Solo (1P -> Portrait)
  solitaire: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  spider: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  freecell: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  pyramid: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  tripeaks: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  golf: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  memory: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  highlow: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  videopoker: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},

  // Solo vs Dealer & 2-Player Duels (<=2P -> Portrait)
  blackjack: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  andarbahar: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  baccarat: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  war: {minPlayers: 2, maxPlayers: 2, defaultPlayers: 2, seatTier: 'solo_2p'},
  speed: {minPlayers: 2, maxPlayers: 2, defaultPlayers: 2, seatTier: 'solo_2p'},
  ginrummy: {minPlayers: 2, maxPlayers: 2, defaultPlayers: 2, seatTier: 'solo_2p'},

  // 3–4 Player Tables (>2P -> Landscape-Only)
  callbreak: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  spades: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  hearts: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  kachuful: {minPlayers: 3, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  mindi: {minPlayers: 4, maxPlayers: 6, defaultPlayers: 4, seatTier: 'table_3_4p', allowedCounts: [4, 6]},
  teendopaanch: {minPlayers: 3, maxPlayers: 3, defaultPlayers: 3, seatTier: 'table_3_4p'},
  courtpiece: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  twentynine: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  euchre: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  donkey: {minPlayers: 3, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  crazy8s: {minPlayers: 2, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  gofish: {minPlayers: 2, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  oldmaid: {minPlayers: 2, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  thirtyone: {minPlayers: 2, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  slapjack: {minPlayers: 2, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},

  // 5–6+ Player Big Party & Casino Tables (>2P -> Landscape-Only Horseshoe)
  teenpatti: {minPlayers: 2, maxPlayers: 6, defaultPlayers: 5, seatTier: 'party_5_plus'},
  rummy: {minPlayers: 2, maxPlayers: 6, defaultPlayers: 5, seatTier: 'party_5_plus'},
  uno: {minPlayers: 2, maxPlayers: 6, defaultPlayers: 5, seatTier: 'party_5_plus'},
  holdem: {minPlayers: 2, maxPlayers: 6, defaultPlayers: 6, seatTier: 'party_5_plus'},
  sattepesatta: {minPlayers: 4, maxPlayers: 6, defaultPlayers: 5, seatTier: 'party_5_plus'},
  bhabhi: {minPlayers: 3, maxPlayers: 6, defaultPlayers: 5, seatTier: 'party_5_plus'},
  bluff: {minPlayers: 3, maxPlayers: 6, defaultPlayers: 5, seatTier: 'party_5_plus'},
  president: {minPlayers: 3, maxPlayers: 6, defaultPlayers: 5, seatTier: 'party_5_plus'},
  spoons: {minPlayers: 4, maxPlayers: 6, defaultPlayers: 5, seatTier: 'party_5_plus'},
  snap: {minPlayers: 2, maxPlayers: 6, defaultPlayers: 5, seatTier: 'party_5_plus'},
  saataath: {minPlayers: 2, maxPlayers: 2, defaultPlayers: 2, seatTier: 'solo_2p'},
  twentyeight: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  fiftysix: {minPlayers: 4, maxPlayers: 6, defaultPlayers: 4, seatTier: 'table_3_4p', allowedCounts: [4, 6]},
  hazari: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  gulamchor: {minPlayers: 3, maxPlayers: 6, defaultPlayers: 4, seatTier: 'table_3_4p'},
  marriage21: {minPlayers: 2, maxPlayers: 5, defaultPlayers: 4, seatTier: 'table_3_4p'},
  mangatha: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  chokdi: {minPlayers: 4, maxPlayers: 8, defaultPlayers: 4, seatTier: 'table_3_4p', allowedCounts: [4, 6, 8]},
  chataay: {minPlayers: 2, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  kaaliteeri: {minPlayers: 4, maxPlayers: 6, defaultPlayers: 4, seatTier: 'table_3_4p'},
  seep: {minPlayers: 2, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p', allowedCounts: [2, 4]},
  sevenupdown: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  palace: {minPlayers: 2, maxPlayers: 5, defaultPlayers: 4, seatTier: 'table_3_4p'},
  bigtwo: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  yaniv: {minPlayers: 2, maxPlayers: 5, defaultPlayers: 4, seatTier: 'table_3_4p'},
  cribbage: {minPlayers: 2, maxPlayers: 2, defaultPlayers: 2, seatTier: 'solo_2p'},
  contractrummy: {minPlayers: 3, maxPlayers: 5, defaultPlayers: 4, seatTier: 'table_3_4p'},
  canasta: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  bidwhist: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  minibridge: {minPlayers: 4, maxPlayers: 4, defaultPlayers: 4, seatTier: 'table_3_4p'},
  threecardpoker: {minPlayers: 1, maxPlayers: 1, defaultPlayers: 1, seatTier: 'solo_2p'},
  omaha: {minPlayers: 2, maxPlayers: 6, defaultPlayers: 5, seatTier: 'party_5_plus'},
  thoso: {minPlayers: 2, maxPlayers: 6, defaultPlayers: 4, seatTier: 'table_3_4p'},
  chataigrid: {minPlayers: 2, maxPlayers: 4, defaultPlayers: 2, seatTier: 'table_3_4p'},
};

export function resolveEffectivePlayers(mode: GameMode, requestedPlayers: number | null): number {
  const spec = GAME_SEAT_SPECS[mode];
  if (requestedPlayers === null) return spec.defaultPlayers;
  const clamped = Math.max(spec.minPlayers, Math.min(spec.maxPlayers, requestedPlayers));
  if (!spec.allowedCounts || spec.allowedCounts.length === 0) return clamped;
  return spec.allowedCounts.reduce((best, cand) =>
    Math.abs(cand - clamped) < Math.abs(best - clamped) ||
    (Math.abs(cand - clamped) === Math.abs(best - clamped) && cand > best)
      ? cand
      : best,
  );
}

export function isLandscapeRequired(mode: GameMode, requestedPlayers: number | null): boolean {
  return resolveEffectivePlayers(mode, requestedPlayers) > 2;
}

export function getOrientationTag(mode: GameMode, requestedPlayers: number | null): string {
  const count = resolveEffectivePlayers(mode, requestedPlayers);
  if (count === 1) return 'Portrait · Solo';
  if (count === 2) return 'Portrait · 2P';
  if (count <= 4) return `Landscape · ${count}P`;
  return `Landscape · ${count}P Big Table`;
}
