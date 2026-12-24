import type {DeckCustomization, GameMode, TableSpeed} from '../types/game';

export interface GamePacingProfile {
  categoryLabel: string;
  thinkMs: number;
  cardActionMs: number;
  penaltyHoldMs: number;
  skipHoldMs: number;
}

const SPEED_MULTIPLIER: Record<TableSpeed, number> = {
  relaxed: 1.45,
  normal: 1.0,
  fast: 0.62,
};

const TRICK_MODES: ReadonlySet<GameMode> = new Set<GameMode>([
  'mindi', 'chokdi', 'courtpiece', 'spades', 'callbreak',
  'twentynine', 'twentyeight', 'fiftysix', 'hearts', 'kachuful',
  'teendopaanch', 'euchre', 'bidwhist', 'minibridge', 'kaaliteeri', 'hazari',
]);

const SHEDDING_MODES: ReadonlySet<GameMode> = new Set<GameMode>([
  'uno', 'crazy8s', 'bhabhi', 'thoso', 'bluff', 'donkey',
  'president', 'sattepesatta', 'saataath', 'bigtwo', 'palace',
  'yaniv', 'oldmaid', 'gulamchor', 'gofish', 'thirtyone',
]);

const RUMMY_CALC_MODES: ReadonlySet<GameMode> = new Set<GameMode>([
  'rummy', 'ginrummy', 'marriage21', 'contractrummy', 'canasta',
  'seep', 'chataigrid', 'chataay', 'cribbage',
]);

const SOLO_MODES: ReadonlySet<GameMode> = new Set<GameMode>([
  'solitaire', 'spider', 'pyramid', 'freecell', 'tripeaks',
  'golf', 'memory', 'highlow', 'videopoker',
]);

export function getBasePacing(mode: GameMode): GamePacingProfile {
  if (SOLO_MODES.has(mode)) {
    return {categoryLabel: 'Solo', thinkMs: 0, cardActionMs: 250, penaltyHoldMs: 0, skipHoldMs: 0};
  }
  if (RUMMY_CALC_MODES.has(mode)) {
    return {categoryLabel: 'Rummy & Calc', thinkMs: 1550, cardActionMs: 750, penaltyHoldMs: 1450, skipHoldMs: 1200};
  }
  if (TRICK_MODES.has(mode)) {
    return {categoryLabel: 'Trick-Taking', thinkMs: 1150, cardActionMs: 600, penaltyHoldMs: 1800, skipHoldMs: 1200};
  }
  if (SHEDDING_MODES.has(mode)) {
    return {categoryLabel: 'Action & Shedding', thinkMs: 1250, cardActionMs: 650, penaltyHoldMs: 1950, skipHoldMs: 1450};
  }
  return {categoryLabel: 'Casino & Fast', thinkMs: 1000, cardActionMs: 550, penaltyHoldMs: 1400, skipHoldMs: 1100};
}

export function getScaledPacing(
  mode: GameMode,
  customization?: Pick<DeckCustomization, 'tableSpeed' | 'pauseOnAction' | 'perGameSettings'>,
): GamePacingProfile {
  const base = getBasePacing(mode);
  const ov = customization?.perGameSettings?.[mode];
  const speed = ov?.tableSpeed ?? customization?.tableSpeed ?? 'normal';
  const mult = SPEED_MULTIPLIER[speed] ?? 1.0;
  const pauseOn = ov?.pauseOnAction ?? customization?.pauseOnAction ?? true;
  return {
    categoryLabel: base.categoryLabel,
    thinkMs: Math.round(base.thinkMs * mult),
    cardActionMs: Math.round(base.cardActionMs * mult),
    penaltyHoldMs: pauseOn ? Math.round(base.penaltyHoldMs * mult) : Math.round(base.cardActionMs * 0.65 * mult),
    skipHoldMs: pauseOn ? Math.round(base.skipHoldMs * mult) : Math.round(base.cardActionMs * 0.6 * mult),
  };
}
