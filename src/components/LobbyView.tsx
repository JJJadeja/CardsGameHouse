import {
  BookOpen,
  Check,
  Code2,
  Edit3,
  Info,
  Play,
  Search,
  Settings,
  Star,
  Trophy,
  Users,
  X,
} from 'lucide-react';
import {useMemo, useState} from 'react';
import type {
  ActiveTab,
  AsyncMatch,
  Card,
  CharacterId,
  DeckCustomization,
  GameCategory,
  GameMode,
  OrientationGroup,
  PlayerProfile,
} from '../types/game';
import {GAME_RULES_MAP} from '../data/gameRules';
import {
  GAME_SEAT_SPECS,
  getOrientationTag,
  resolveEffectivePlayers,
} from '../data/gameSeatConfig';
import {triggerHaptic} from '../utils/feedback';
import {
  AnimatedToonCharacter,
  CHARACTER_ROSTER,
  TOON_MOOD_META,
  type ToonMood,
} from './AnimatedToonCharacter';
import {AnimatedOpponentAvatar, TOON_OPPONENTS} from './OpponentAvatars';
import {PlayingCard} from './PlayingCard';

interface LobbyViewProps {
  profile: PlayerProfile;
  customization: DeckCustomization;
  requestedPlayers: number | null;
  onChangeRequestedPlayers: (count: number | null) => void;
  onUpdateProfileName: (name: string) => void;
  onSelectCharacter: (id: CharacterId) => void;
  onToggleFavoriteGame: (mode: GameMode) => void;
  onLaunchGame: (mode: GameMode) => void;
  onNavigateTab: (tab: ActiveTab) => void;
  asyncMatches: AsyncMatch[];
  onResumeAsyncMatch: (match: AsyncMatch) => void;
}

interface GameCatalogItem {
  id: GameMode;
  title: string;
  subtitle: string;
  category: Exclude<GameCategory, 'all' | 'favorites'>;
  cards: Card[];
}

const GAME_CATALOG: GameCatalogItem[] = [
  {
    id: 'kachuful',
    title: 'KACHUFUL',
    subtitle: '3–4 Players · Judgement',
    category: 'trick',
    cards: [
      {id: 'cat-kac-1', suit: 'spades', rank: 'A'},
      {id: 'cat-kac-2', suit: 'diamonds', rank: 'K'},
    ],
  },
  {
    id: 'mindi',
    title: 'MINDI (DEHLA PAKAD)',
    subtitle: '4 / 6P · Hide or Cut · Dehla',
    category: 'trick',
    cards: [
      {id: 'cat-min-1', suit: 'hearts', rank: '10'},
      {id: 'cat-min-2', suit: 'spades', rank: '10'},
    ],
  },
  {
    id: 'teendopaanch',
    title: 'TEEN DO PAANCH (3-2-5)',
    subtitle: '3 Players · 30 Cards',
    category: 'trick',
    cards: [
      {id: 'cat-325-1', suit: 'hearts', rank: '5'},
      {id: 'cat-325-2', suit: 'spades', rank: '3'},
    ],
  },
  {
    id: 'teenpatti',
    title: 'TEEN PATTI',
    subtitle: 'Classic · Muflis · AK47',
    category: 'casino',
    cards: [
      {id: 'cat-tp-1', suit: 'spades', rank: 'A'},
      {id: 'cat-tp-2', suit: 'hearts', rank: 'A'},
    ],
  },
  {
    id: 'rummy',
    title: 'INDIAN RUMMY',
    subtitle: '13 Cards · Cut Joker',
    category: 'shedding',
    cards: [
      {id: 'cat-rum-1', suit: 'diamonds', rank: '2'},
      {id: 'cat-rum-2', suit: 'diamonds', rank: '3'},
    ],
  },
  {
    id: 'sattepesatta',
    title: 'SATTE PE SATTA',
    subtitle: '4 Players · Badam Satti',
    category: 'shedding',
    cards: [
      {id: 'cat-sat-1', suit: 'hearts', rank: '7'},
      {id: 'cat-sat-2', suit: 'spades', rank: '7'},
    ],
  },
  {
    id: 'bhabhi',
    title: 'BHABHI (THULLA)',
    subtitle: '4 Players · Get Away',
    category: 'shedding',
    cards: [
      {id: 'cat-bha-1', suit: 'spades', rank: 'A'},
      {id: 'cat-bha-2', suit: 'clubs', rank: 'J'},
    ],
  },
  {
    id: 'courtpiece',
    title: 'COURT PIECE (RANG)',
    subtitle: '4 Players · First to 7',
    category: 'trick',
    cards: [
      {id: 'cat-cp-1', suit: 'clubs', rank: 'K'},
      {id: 'cat-cp-2', suit: 'hearts', rank: 'Q'},
    ],
  },
  {
    id: 'twentynine',
    title: '29 (TWENTY-NINE)',
    subtitle: '32 Cards · J=3, 9=2',
    category: 'trick',
    cards: [
      {id: 'cat-29-1', suit: 'spades', rank: 'J'},
      {id: 'cat-29-2', suit: 'hearts', rank: '9'},
    ],
  },
  {
    id: 'bluff',
    title: 'BLUFF (CHEAT)',
    subtitle: '4 Players · Party Lie',
    category: 'shedding',
    cards: [
      {id: 'cat-blf-1', suit: 'diamonds', rank: 'Q'},
      {id: 'cat-blf-2', suit: 'clubs', rank: 'A'},
    ],
  },
  {
    id: 'andarbahar',
    title: 'ANDAR BAHAR',
    subtitle: 'Katti · Middle Joker',
    category: 'party',
    cards: [
      {id: 'cat-ab-1', suit: 'hearts', rank: 'K'},
      {id: 'cat-ab-2', suit: 'clubs', rank: 'K'},
    ],
  },
  {
    id: 'saataath',
    title: 'SAAT-AATH (7-8)',
    subtitle: '2 Players · 30 Cards · Hukam',
    category: 'trick',
    cards: [
      {id: 'cat-sa-1', suit: 'spades', rank: '8'},
      {id: 'cat-sa-2', suit: 'hearts', rank: '7'},
    ],
  },
  {
    id: 'twentyeight',
    title: '28 (TWENTY-EIGHT)',
    subtitle: '4 Players · Hidden Trump',
    category: 'trick',
    cards: [
      {id: 'cat-28-1', suit: 'hearts', rank: 'J'},
      {id: 'cat-28-2', suit: 'clubs', rank: '9'},
    ],
  },
  {
    id: 'fiftysix',
    title: '56 (FIFTY-SIX)',
    subtitle: '4–6 Players · Double 48-Deck',
    category: 'trick',
    cards: [
      {id: 'cat-56-1', suit: 'spades', rank: 'J'},
      {id: 'cat-56-2', suit: 'diamonds', rank: '9'},
    ],
  },
  {
    id: 'hazari',
    title: 'HAZARI (1000 PTS)',
    subtitle: '4 Players · 3+3+3+4 Groups',
    category: 'trick',
    cards: [
      {id: 'cat-hz-1', suit: 'diamonds', rank: 'A'},
      {id: 'cat-hz-2', suit: 'diamonds', rank: 'K'},
    ],
  },
  {
    id: 'gulamchor',
    title: 'GULAM CHOR',
    subtitle: '3–6 Players · Dodge ♠J Thief',
    category: 'party',
    cards: [
      {id: 'cat-gc-1', suit: 'spades', rank: 'J'},
      {id: 'cat-gc-2', suit: 'hearts', rank: 'Q'},
    ],
  },
  {
    id: 'marriage21',
    title: '21-CARD MARRIAGE',
    subtitle: '2–5 Players · Tiplu & Maal',
    category: 'shedding',
    cards: [
      {id: 'cat-m21-1', suit: 'hearts', rank: '6'},
      {id: 'cat-m21-2', suit: 'hearts', rank: '7'},
    ],
  },
  {
    id: 'mangatha',
    title: 'MANGATHA (CUT & DEAL)',
    subtitle: '2–6 Players · Ullae & Veliae',
    category: 'party',
    cards: [
      {id: 'cat-mg-1', suit: 'spades', rank: 'A'},
      {id: 'cat-mg-2', suit: 'diamonds', rank: '7'},
    ],
  },
  {
    id: 'chokdi',
    title: 'CHOKDI',
    subtitle: '4 / 6 / 8P · Hide or Cut · 2-Deck',
    category: 'trick',
    cards: [
      {id: 'cat-chk-1', suit: 'spades', rank: 'A'},
      {id: 'cat-chk-2', suit: 'hearts', rank: 'K'},
    ],
  },
  {
    id: 'callbreak',
    title: 'CALL BREAK',
    subtitle: '4 Players · Lakadi',
    category: 'trick',
    cards: [
      {id: 'cat-cb-1', suit: 'spades', rank: 'A'},
      {id: 'cat-cb-2', suit: 'diamonds', rank: 'K'},
    ],
  },
  {
    id: 'spades',
    title: 'SPADES',
    subtitle: '4 Players · Partner',
    category: 'trick',
    cards: [
      {id: 'cat-sp-1', suit: 'spades', rank: 'A'},
      {id: 'cat-sp-2', suit: 'spades', rank: '10'},
    ],
  },
  {
    id: 'hearts',
    title: 'HEARTS',
    subtitle: '4 Players · Penalty',
    category: 'trick',
    cards: [
      {id: 'cat-ht-1', suit: 'spades', rank: 'Q'},
      {id: 'cat-ht-2', suit: 'hearts', rank: '3'},
    ],
  },
  {
    id: 'euchre',
    title: 'EUCHRE',
    subtitle: '24 Cards · Bowers',
    category: 'trick',
    cards: [
      {id: 'cat-eu-1', suit: 'spades', rank: 'J'},
      {id: 'cat-eu-2', suit: 'clubs', rank: 'J'},
    ],
  },
  {
    id: 'solitaire',
    title: 'SOLITAIRE',
    subtitle: 'Solo · Klondike',
    category: 'solo',
    cards: [
      {id: 'cat-sol-1', suit: 'hearts', rank: 'K'},
      {id: 'cat-sol-2', suit: 'spades', rank: 'Q'},
    ],
  },
  {
    id: 'spider',
    title: 'SPIDER SOLITAIRE',
    subtitle: 'Solo · 2-Suit Runs',
    category: 'solo',
    cards: [
      {id: 'cat-spd-1', suit: 'spades', rank: 'K'},
      {id: 'cat-spd-2', suit: 'spades', rank: 'Q'},
    ],
  },
  {
    id: 'freecell',
    title: 'FREECELL',
    subtitle: 'Solo · 4 Open Cells',
    category: 'solo',
    cards: [
      {id: 'cat-fc-1', suit: 'hearts', rank: 'A'},
      {id: 'cat-fc-2', suit: 'clubs', rank: '2'},
    ],
  },
  {
    id: 'pyramid',
    title: 'PYRAMID SOLITAIRE',
    subtitle: 'Solo · Pairs to 13',
    category: 'solo',
    cards: [
      {id: 'cat-pyr-1', suit: 'diamonds', rank: '10'},
      {id: 'cat-pyr-2', suit: 'clubs', rank: '3'},
    ],
  },
  {
    id: 'ginrummy',
    title: 'GIN RUMMY',
    subtitle: '10 Cards · Knock & Gin',
    category: 'shedding',
    cards: [
      {id: 'cat-gin-1', suit: 'hearts', rank: '4'},
      {id: 'cat-gin-2', suit: 'hearts', rank: '5'},
    ],
  },
  {
    id: 'crazy8s',
    title: 'CRAZY 8S',
    subtitle: '2–4 Players · Wild 8',
    category: 'shedding',
    cards: [
      {id: 'cat-c8-1', suit: 'diamonds', rank: '8'},
      {id: 'cat-c8-2', suit: 'clubs', rank: '2'},
    ],
  },
  {
    id: 'president',
    title: 'PRESIDENT (DAIFUGO)',
    subtitle: '4 Players · Climb Ranks',
    category: 'shedding',
    cards: [
      {id: 'cat-prs-1', suit: 'spades', rank: '2'},
      {id: 'cat-prs-2', suit: 'hearts', rank: 'A'},
    ],
  },
  {
    id: 'holdem',
    title: "TEXAS HOLD'EM",
    subtitle: 'Poker · Flop/Turn/River',
    category: 'casino',
    cards: [
      {id: 'cat-hld-1', suit: 'spades', rank: 'A'},
      {id: 'cat-hld-2', suit: 'spades', rank: 'K'},
    ],
  },
  {
    id: 'blackjack',
    title: 'BLACKJACK 21',
    subtitle: '1v1 · Classic 21',
    category: 'casino',
    cards: [
      {id: 'cat-bj-1', suit: 'spades', rank: 'A'},
      {id: 'cat-bj-2', suit: 'hearts', rank: 'J'},
    ],
  },
  {
    id: 'baccarat',
    title: 'BACCARAT',
    subtitle: 'Punto Banco · Natural 9',
    category: 'casino',
    cards: [
      {id: 'cat-bac-1', suit: 'diamonds', rank: '9'},
      {id: 'cat-bac-2', suit: 'clubs', rank: 'K'},
    ],
  },
  {
    id: 'videopoker',
    title: 'VIDEO POKER',
    subtitle: '5-Card Draw · Jacks+',
    category: 'casino',
    cards: [
      {id: 'cat-vp-1', suit: 'hearts', rank: 'J'},
      {id: 'cat-vp-2', suit: 'diamonds', rank: 'J'},
    ],
  },
  {
    id: 'donkey',
    title: 'DONKEY (GADHA)',
    subtitle: '4 Players · 4-of-a-Kind',
    category: 'party',
    cards: [
      {id: 'cat-dnk-1', suit: 'clubs', rank: 'Q'},
      {id: 'cat-dnk-2', suit: 'hearts', rank: 'Q'},
    ],
  },
  {
    id: 'speed',
    title: 'SPEED (SPIT)',
    subtitle: 'Real-Time · ±1 Rank',
    category: 'party',
    cards: [
      {id: 'cat-spd2-1', suit: 'diamonds', rank: '6'},
      {id: 'cat-spd2-2', suit: 'clubs', rank: '7'},
    ],
  },
  {
    id: 'war',
    title: 'WAR (BATTLE)',
    subtitle: '1v1 · High Card Duel',
    category: 'party',
    cards: [
      {id: 'cat-war-1', suit: 'spades', rank: 'A'},
      {id: 'cat-war-2', suit: 'hearts', rank: 'K'},
    ],
  },
  {
    id: 'slapjack',
    title: 'SLAPJACK',
    subtitle: 'Reflex · Slap the Jack',
    category: 'party',
    cards: [
      {id: 'cat-slp-1', suit: 'hearts', rank: 'J'},
      {id: 'cat-slp-2', suit: 'spades', rank: 'J'},
    ],
  },
  {
    id: 'uno',
    title: 'UNO',
    subtitle: '4 Players · Colors & Wild +4',
    category: 'shedding',
    cards: [
      {id: 'cat-uno-1', suit: 'hearts', rank: '4'},
      {id: 'cat-uno-2', suit: 'diamonds', rank: '2'},
    ],
  },
  {
    id: 'tripeaks',
    title: 'TRIPEAKS SOLITAIRE',
    subtitle: 'Solo · 3-Peak Pyramid',
    category: 'solo',
    cards: [
      {id: 'cat-tpk-1', suit: 'spades', rank: '3'},
      {id: 'cat-tpk-2', suit: 'hearts', rank: '4'},
    ],
  },
  {
    id: 'gofish',
    title: 'GO FISH',
    subtitle: '4 Players · Collect 4-Books',
    category: 'party',
    cards: [
      {id: 'cat-gf-1', suit: 'clubs', rank: '7'},
      {id: 'cat-gf-2', suit: 'hearts', rank: '7'},
    ],
  },
  {
    id: 'oldmaid',
    title: 'OLD MAID',
    subtitle: '4 Players · Dodge Q♠',
    category: 'party',
    cards: [
      {id: 'cat-om-1', suit: 'spades', rank: 'Q'},
      {id: 'cat-om-2', suit: 'diamonds', rank: 'K'},
    ],
  },
  {
    id: 'snap',
    title: 'SNAP!',
    subtitle: 'Reflex · Match Center Rank',
    category: 'party',
    cards: [
      {id: 'cat-snp-1', suit: 'hearts', rank: '8'},
      {id: 'cat-snp-2', suit: 'spades', rank: '8'},
    ],
  },
  {
    id: 'thirtyone',
    title: '31 (SCAT / BLITZ)',
    subtitle: '4 Players · Build 31 in Suit',
    category: 'shedding',
    cards: [
      {id: 'cat-31-1', suit: 'hearts', rank: 'A'},
      {id: 'cat-31-2', suit: 'hearts', rank: '10'},
    ],
  },
  {
    id: 'golf',
    title: 'GOLF SOLITAIRE',
    subtitle: 'Solo · ±1 Rank Columns',
    category: 'solo',
    cards: [
      {id: 'cat-glf-1', suit: 'clubs', rank: '5'},
      {id: 'cat-glf-2', suit: 'diamonds', rank: '6'},
    ],
  },
  {
    id: 'memory',
    title: 'MEMORY MATCH',
    subtitle: 'Solo · Flip & Pair Grid',
    category: 'solo',
    cards: [
      {id: 'cat-mem-1', suit: 'hearts', rank: '9'},
      {id: 'cat-mem-2', suit: 'diamonds', rank: '9'},
    ],
  },
  {
    id: 'highlow',
    title: 'HIGH-LOW STREAK',
    subtitle: 'Casino · Double or Cash Out',
    category: 'casino',
    cards: [
      {id: 'cat-hl-1', suit: 'spades', rank: 'K'},
      {id: 'cat-hl-2', suit: 'clubs', rank: '2'},
    ],
  },
  {
    id: 'spoons',
    title: 'SPOONS',
    subtitle: 'Party · 4-of-a-Kind Grab',
    category: 'party',
    cards: [
      {id: 'cat-spn-1', suit: 'diamonds', rank: 'J'},
      {id: 'cat-spn-2', suit: 'hearts', rank: 'J'},
    ],
  },
  {
    id: 'chataay',
    title: 'CHATAAY (MAT COMBO)',
    subtitle: '2–4 Players · Trio & Seq Mat',
    category: 'party',
    cards: [
      {id: 'cat-cht-1', suit: 'hearts', rank: 'A'},
      {id: 'cat-cht-2', suit: 'hearts', rank: 'K'},
    ],
  },
  {
    id: 'kaaliteeri',
    title: 'KAALI TEERI (3♠)',
    subtitle: '4–6 Players · Secret Partner · 250 Pts',
    category: 'trick',
    cards: [
      {id: 'cat-kt-1', suit: 'spades', rank: '3'},
      {id: 'cat-kt-2', suit: 'spades', rank: 'A'},
    ],
  },
  {
    id: 'seep',
    title: 'SEEP / SWEEP',
    subtitle: '2P / 4P · House Capture · +50 Sweep',
    category: 'party',
    cards: [
      {id: 'cat-sep-1', suit: 'diamonds', rank: '10'},
      {id: 'cat-sep-2', suit: 'spades', rank: 'Q'},
    ],
  },
  {
    id: 'sevenupdown',
    title: '7 UP – 7 DOWN',
    subtitle: 'Casino · <7, =7 (4x), >7 Flip',
    category: 'casino',
    cards: [
      {id: 'cat-7ud-1', suit: 'hearts', rank: '7'},
      {id: 'cat-7ud-2', suit: 'spades', rank: 'K'},
    ],
  },
  {
    id: 'palace',
    title: 'PALACE (KARMA)',
    subtitle: '2–5 Players · Blind, Burn 10 & Reset 2',
    category: 'shedding',
    cards: [
      {id: 'cat-pal-1', suit: 'diamonds', rank: '10'},
      {id: 'cat-pal-2', suit: 'spades', rank: '2'},
    ],
  },
  {
    id: 'bigtwo',
    title: 'BIG TWO (DAI DI)',
    subtitle: '4 Players · 2♠ Highest · Poker Combos',
    category: 'shedding',
    cards: [
      {id: 'cat-bt-1', suit: 'spades', rank: '2'},
      {id: 'cat-bt-2', suit: 'diamonds', rank: '3'},
    ],
  },
  {
    id: 'yaniv',
    title: 'YANIV / ASSAF',
    subtitle: '2–5 Players · Call ≤7 & Assaf Ambush',
    category: 'shedding',
    cards: [
      {id: 'cat-ynv-1', suit: 'clubs', rank: 'A'},
      {id: 'cat-ynv-2', suit: 'hearts', rank: '2'},
    ],
  },
  {
    id: 'cribbage',
    title: 'CRIBBAGE (121 PEGS)',
    subtitle: '2 Players · 15s, Runs, Go & Crib',
    category: 'party',
    cards: [
      {id: 'cat-crb-1', suit: 'hearts', rank: '5'},
      {id: 'cat-crb-2', suit: 'spades', rank: 'J'},
    ],
  },
  {
    id: 'contractrummy',
    title: 'SHANGHAI CONTRACT RUMMY',
    subtitle: '3–5 Players · Sets & Runs Contracts',
    category: 'shedding',
    cards: [
      {id: 'cat-ctr-1', suit: 'clubs', rank: '9'},
      {id: 'cat-ctr-2', suit: 'clubs', rank: '10'},
    ],
  },
  {
    id: 'canasta',
    title: 'CANASTA PARTNERSHIP',
    subtitle: '4 Players · 2 Decks · Wild 2s · 7-Melds',
    category: 'shedding',
    cards: [
      {id: 'cat-cns-1', suit: 'hearts', rank: '2'},
      {id: 'cat-cns-2', suit: 'spades', rank: 'A'},
    ],
  },
  {
    id: 'bidwhist',
    title: 'BID WHIST (KITTY)',
    subtitle: '4 Players · Uptown / Downtown / NT',
    category: 'trick',
    cards: [
      {id: 'cat-bw-1', suit: 'spades', rank: 'A'},
      {id: 'cat-bw-2', suit: 'clubs', rank: '2'},
    ],
  },
  {
    id: 'minibridge',
    title: 'MINI-BRIDGE (DUMMY)',
    subtitle: '4 Players · Contract + Visible Dummy',
    category: 'trick',
    cards: [
      {id: 'cat-mbr-1', suit: 'hearts', rank: 'A'},
      {id: 'cat-mbr-2', suit: 'hearts', rank: 'Q'},
    ],
  },
  {
    id: 'threecardpoker',
    title: '3-CARD POKER',
    subtitle: 'Casino · Ante & Pair Plus vs Dealer',
    category: 'casino',
    cards: [
      {id: 'cat-3cp-1', suit: 'spades', rank: 'Q'},
      {id: 'cat-3cp-2', suit: 'spades', rank: 'K'},
    ],
  },
  {
    id: 'omaha',
    title: "OMAHA HOLD'EM POKER",
    subtitle: '2–6 Players · Strict 2 Hole + 3 Board',
    category: 'casino',
    cards: [
      {id: 'cat-omh-1', suit: 'diamonds', rank: 'A'},
      {id: 'cat-omh-2', suit: 'hearts', rank: 'A'},
    ],
  },
  {
    id: 'thoso',
    title: 'THOSO (GUJARATI STACK)',
    subtitle: '2–6P · Open Stack Chain → Bhabhi',
    category: 'shedding',
    cards: [
      {id: 'cat-ths-1', suit: 'spades', rank: 'A'},
      {id: 'cat-ths-2', suit: 'hearts', rank: '5'},
    ],
  },
];

const CATEGORIES: {id: GameCategory; label: string}[] = [
  {id: 'all', label: 'All (63)'},
  {id: 'trick', label: 'Trick-Taking (17)'},
  {id: 'shedding', label: 'Rummy & Shedding (16)'},
  {id: 'party', label: 'Party & Reflex (14)'},
  {id: 'casino', label: 'Casino & Poker (9)'},
  {id: 'solo', label: 'Solo & Solitaire (7)'},
  {id: 'favorites', label: 'Favorites'},
];

const ORIENTATION_GROUPS: {id: OrientationGroup; label: string}[] = [
  {id: 'all', label: 'All Layouts'},
  {id: 'solo_2p', label: 'Portrait · Solo & 2P'},
  {id: 'table_3_4p', label: 'Landscape · 3–4P'},
  {id: 'party_5_plus', label: 'Landscape · 5–8P'},
];

const SEAT_OPTIONS: {value: number | null; label: string}[] = [
  {value: null, label: 'Auto'},
  {value: 2, label: '2P'},
  {value: 3, label: '3P'},
  {value: 4, label: '4P'},
  {value: 5, label: '5P'},
  {value: 6, label: '6P'},
  {value: 8, label: '8P'},
];

export function LobbyView({
  profile,
  customization,
  requestedPlayers,
  onChangeRequestedPlayers,
  onUpdateProfileName,
  onSelectCharacter,
  onToggleFavoriteGame,
  onLaunchGame,
  onNavigateTab,
  asyncMatches,
  onResumeAsyncMatch,
}: LobbyViewProps) {
  const [editingName, setEditingName] = useState(false);
  const [draftName, setDraftName] = useState(profile.name);
  const [searchQuery, setSearchQuery] = useState('');
  const [category, setCategory] = useState<GameCategory>('all');
  const [orientationGroup, setOrientationGroup] = useState<OrientationGroup>('all');
  const [lobbyMood, setLobbyMood] = useState<ToonMood>('idle');
  const [showLobbyBubble, setShowLobbyBubble] = useState(false);
  const [infoGameMode, setInfoGameMode] = useState<GameMode | null>(null);

  const cycleLobbyMood = () => {
    const order: ToonMood[] = ['idle', 'happy', 'think', 'shock'];
    const next = order[(order.indexOf(lobbyMood) + 1) % order.length];
    setLobbyMood(next);
    setShowLobbyBubble(true);
    triggerHaptic('tap', customization.hapticsEnabled);
  };

  const commitName = () => {
    const cleaned = draftName.trim().slice(0, 20);
    if (cleaned) onUpdateProfileName(cleaned);
    setEditingName(false);
  };

  const filteredGames = useMemo(() => {
    return GAME_CATALOG.filter((g) => {
      const matchesSearch =
        !searchQuery.trim() ||
        g.title.toLowerCase().includes(searchQuery.toLowerCase()) ||
        g.subtitle.toLowerCase().includes(searchQuery.toLowerCase());
      if (!matchesSearch) return false;

      if (orientationGroup !== 'all') {
        const effCount = resolveEffectivePlayers(g.id, requestedPlayers);
        if (orientationGroup === 'solo_2p' && effCount > 2) return false;
        if (orientationGroup === 'table_3_4p' && (effCount < 3 || effCount > 4)) return false;
        if (orientationGroup === 'party_5_plus' && (effCount < 5 && GAME_SEAT_SPECS[g.id].maxPlayers < 5)) {
          return false;
        }
        if (orientationGroup === 'party_5_plus' && effCount < 5 && requestedPlayers !== null) {
          return false;
        }
      }

      if (category === 'all') return true;
      if (category === 'favorites') return profile.favoriteGames.includes(g.id);
      return g.category === category;
    }).sort((a, b) =>
      a.title.localeCompare(b.title, undefined, {numeric: true, sensitivity: 'base'})
    );
  }, [searchQuery, category, orientationGroup, requestedPlayers, profile.favoriteGames]);

  const activeTurnCount = asyncMatches.filter((m) => m.isYourTurn).length;

  return (
    <div className="max-w-2xl mx-auto px-3 sm:px-5 py-4 sm:py-6">
      {/* Polished Glowing Wooden Table Rim & Emerald Gold Felt Cabinet */}
      <div className="wood-desk-frame p-2 sm:p-3 rounded-[30px] relative">
        <div className="relative rounded-[22px] wood-desk-inlay felt-glow-surface bg-gradient-to-b from-[#0C3527] via-[#09271D] to-[#071D15] p-4 sm:p-6 space-y-5">
        {/* Top Player Header */}
        <header className="flex items-center justify-between gap-3">
          <div className="min-w-0">
            {editingName ? (
              <div className="flex items-center gap-1.5">
                <input
                  type="text"
                  value={draftName}
                  onChange={(e) => setDraftName(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && commitName()}
                  maxLength={20}
                  aria-label="Edit player name"
                  className="px-2 py-1 text-xs bg-black/40 text-white border border-[#E7C66C] rounded-lg w-32 focus:outline-none"
                />
                <button
                  type="button"
                  onClick={commitName}
                  aria-label="Save player name"
                  className="p-1 bg-[#E7C66C] text-[#1A1306] rounded-lg cursor-pointer"
                >
                  <Check className="w-3.5 h-3.5" />
                </button>
              </div>
            ) : (
              <div className="flex items-center gap-1.5">
                <span className="font-display font-bold text-lg tracking-wide text-white uppercase truncate">
                  {profile.name}
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setDraftName(profile.name);
                    setEditingName(true);
                  }}
                  aria-label="Edit player name"
                  className="text-[#E7C66C]/80 hover:text-[#E7C66C] cursor-pointer"
                >
                  <Edit3 className="w-3.5 h-3.5" />
                </button>
              </div>
            )}
            <div className="text-[11px] font-medium text-emerald-300 flex items-center gap-1.5">
              <span>Offline Ready ✓</span>
              <span className="text-white/30" aria-hidden="true">
                ·
              </span>
              <span className="text-[#EED27E] tabular-nums">ELO {profile.elo}</span>
            </div>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => onNavigateTab('leaderboard')}
              aria-label="Leaderboards and chat"
              className="w-9 h-9 rounded-full bg-gradient-to-b from-[#EED27E]/20 to-[#B78D33]/20 border border-[#C9A44C]/50 flex items-center justify-center text-[#EED27E] hover:bg-[#C9A44C]/30 cursor-pointer"
            >
              <Trophy className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => onNavigateTab('customize')}
              aria-label="Deck customization settings"
              className="w-9 h-9 rounded-full bg-gradient-to-b from-[#EED27E]/20 to-[#B78D33]/20 border border-[#C9A44C]/50 flex items-center justify-center text-[#EED27E] hover:bg-[#C9A44C]/30 cursor-pointer"
            >
              <Settings className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => onNavigateTab('kotlin')}
              aria-label="Expo mobile and Kotlin APK build setup"
              className="w-9 h-9 rounded-full bg-gradient-to-b from-[#EED27E]/20 to-[#B78D33]/20 border border-[#C9A44C]/50 flex items-center justify-center text-[#EED27E] hover:bg-[#C9A44C]/30 cursor-pointer"
            >
              <Code2 className="w-4 h-4" />
            </button>
          </div>
        </header>

        {/* Frameless Holy Board-Game Character & Toon Rivals Stage */}
        <section className="pt-4 flex flex-col items-center text-center">
          <div className="w-full flex items-end justify-center gap-1 sm:gap-2 px-1">
            {/* User's Large Free-Standing 2D Character Sprite */}
            <div className="shrink-0 -mb-2 z-10">
              <AnimatedToonCharacter
                characterId={profile.selectedCharacter}
                mood={lobbyMood}
                size="lg"
                activeTurn={lobbyMood === 'think'}
                speechBubble={showLobbyBubble ? TOON_MOOD_META[lobbyMood].defaultBanter : null}
                onClick={cycleLobbyMood}
                ariaLabel="Tap to cycle your 2D character expression"
              />
            </div>

            {/* 4 Free-Standing Toon Opponents Behind the Ribbon */}
            <div className="flex items-end justify-center gap-0.5 sm:gap-2 -mb-1.5">
              {TOON_OPPONENTS.map((opp, idx) => {
                const isSelected = profile.selectedOpponent === opp.id;
                return (
                  <button
                    key={opp.id}
                    type="button"
                    onClick={() => onNavigateTab('opponents')}
                    title={`${opp.name} · ${opp.role}`}
                    className={`group flex flex-col items-center transition-transform hover:-translate-y-1 cursor-pointer ${
                      isSelected ? 'scale-105' : 'opacity-90'
                    }`}
                  >
                    <AnimatedOpponentAvatar
                      id={opp.id}
                      isActiveTurn={isSelected}
                      mood={isSelected ? 'happy' : 'idle'}
                      index={idx}
                      className="w-14 h-16 sm:w-18 sm:h-20 drop-shadow-[0_8px_12px_rgba(0,0,0,0.65)]"
                    />
                  </button>
                );
              })}
            </div>
          </div>

          <div className="relative z-20 w-full max-w-lg bg-gradient-to-r from-[#B88B32] via-[#F2D583] to-[#B88B32] text-[#1D1505] font-display font-bold text-xs sm:text-sm tracking-wide py-1.5 px-4 rounded-xl shadow-[0_6px_18px_rgba(0,0,0,0.55)] border border-[#FFF2BE]/70">
            63 CARD GAMES · LARGE CLUBHOUSE
          </div>

          <div className="flex flex-wrap items-center justify-center gap-1.5 mt-2.5">
            {(['idle', 'happy', 'think', 'shock'] as ToonMood[]).map((mood) => (
              <button
                key={mood}
                type="button"
                onClick={() => {
                  setLobbyMood(mood);
                  setShowLobbyBubble(true);
                  triggerHaptic('tap', customization.hapticsEnabled);
                }}
                className={`px-2.5 py-1 rounded-lg text-[11px] font-semibold border transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                  lobbyMood === mood
                    ? 'bg-[#EED27E] text-[#1A1306] border-[#FFF2BE]'
                    : 'bg-black/30 text-emerald-100/80 border-white/15 hover:border-[#EED27E]/60'
                }`}
              >
                {TOON_MOOD_META[mood].label}
              </button>
            ))}
          </div>

          <div className="flex flex-wrap items-center justify-center gap-1.5 mt-2">
            <span className="text-[11px] text-emerald-100/70 mr-1">Your 2D Hero:</span>
            {CHARACTER_ROSTER.map((char) => {
              const active = profile.selectedCharacter === char.id;
              return (
                <button
                  key={char.id}
                  type="button"
                  onClick={() => {
                    onSelectCharacter(char.id);
                    setShowLobbyBubble(true);
                    triggerHaptic('tap', customization.hapticsEnabled);
                  }}
                  className={`px-2.5 py-1 rounded-lg text-[11px] font-semibold border transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                    active
                      ? 'bg-[#EED27E]/25 text-[#FFF0B8] border-[#EED27E]'
                      : 'bg-black/25 text-emerald-100/75 border-white/10 hover:border-white/30'
                  }`}
                >
                  {char.name}
                </button>
              );
            })}
          </div>
        </section>

        {/* Search Input */}
        <div className="relative">
          <Search className="w-4 h-4 text-[#EED27E]/70 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search offline card games..."
            aria-label="Search card games"
            className="w-full pl-10 pr-4 py-2.5 text-sm bg-[#061C14] text-white border border-[#C9A44C]/40 rounded-xl placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-[#E7C66C]"
          />
        </div>

        {/* Orientation & Player Count Organizer */}
        <div className="space-y-2">
          <div className="flex items-center gap-2 overflow-x-auto pb-1">
            {ORIENTATION_GROUPS.map((grp) => {
              const active = orientationGroup === grp.id;
              return (
                <button
                  key={grp.id}
                  type="button"
                  onClick={() => setOrientationGroup(grp.id)}
                  className={`px-3 py-1.5 text-[11px] font-semibold rounded-xl border whitespace-nowrap shrink-0 transition-colors cursor-pointer ${
                    active
                      ? 'bg-[#EED27E] text-[#1A1306] border-[#FFF0B8]'
                      : 'bg-black/30 text-emerald-100/85 border-[#C9A44C]/30 hover:border-[#E7C66C]/70'
                  }`}
                >
                  {grp.label}
                </button>
              );
            })}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-emerald-100/80">
            <span>Table Seats (≤2P Portrait · 3–8P Landscape):</span>
            <div className="inline-flex items-center gap-1 bg-black/30 p-0.5 rounded-lg border border-[#C9A44C]/25">
              {SEAT_OPTIONS.map((opt) => (
                <button
                  key={opt.label}
                  type="button"
                  onClick={() => onChangeRequestedPlayers(opt.value)}
                  className={`px-2 py-0.5 rounded-md font-semibold cursor-pointer ${
                    requestedPlayers === opt.value
                      ? 'bg-[#EED27E] text-[#1A1306]'
                      : 'text-emerald-100/80 hover:text-white'
                  }`}
                >
                  {opt.label}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Interactive Category Tabs */}
        <div className="flex items-center gap-2 overflow-x-auto pb-1">
          {CATEGORIES.map((cat) => {
            const active = category === cat.id;
            return (
              <button
                key={cat.id}
                type="button"
                onClick={() => setCategory(cat.id)}
                className={`px-3.5 py-1.5 text-xs font-semibold rounded-xl border whitespace-nowrap shrink-0 transition-colors cursor-pointer ${
                  active
                    ? 'bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] border-[#FFF0B8]'
                    : 'bg-[#082219] text-emerald-100/85 border-[#C9A44C]/35 hover:border-[#E7C66C]/70'
                }`}
              >
                {cat.label}
              </button>
            );
          })}
        </div>

        {/* 2-Column Game Tile Grid */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          {filteredGames.map((game) => {
            const isFav = profile.favoriteGames.includes(game.id);
            const orientationInfo = getOrientationTag(game.id, requestedPlayers);
            return (
              <div
                key={game.id}
                className="relative bg-gradient-to-b from-[#114231] to-[#0C3124] border border-[#C9A44C]/45 hover:border-[#EED27E] rounded-2xl p-3.5 flex items-center gap-3 shadow-md transition-all group"
              >
                {/* Clickable main launch area */}
                <button
                  type="button"
                  onClick={() => {
                    triggerHaptic('tap', customization.hapticsEnabled);
                    onLaunchGame(game.id);
                  }}
                  className="flex items-center gap-3 flex-1 min-w-0 text-left cursor-pointer"
                >
                  <div className="flex items-center -space-x-9 shrink-0 pl-0.5">
                    {game.cards.map((c, idx) => (
                      <div
                        key={c.id}
                        style={{transform: `rotate(${idx === 0 ? -8 : 8}deg)`}}
                        className="scale-90 origin-center"
                      >
                        <PlayingCard
                          card={c}
                          cardFace={customization.cardFace}
                          roundedCorners={customization.roundedCorners}
                          size="sm"
                        />
                      </div>
                    ))}
                  </div>

                  <div className="min-w-0">
                    <div className="font-display font-bold text-sm sm:text-base text-white tracking-wide group-hover:text-[#F3D785] transition-colors truncate">
                      {game.title}
                    </div>
                    <div className="text-xs text-emerald-200/80 mt-0.5 truncate">
                      {game.subtitle}
                    </div>
                    <div className="text-[11px] font-medium text-[#EED27E]/90 mt-0.5 truncate">
                      {orientationInfo}
                    </div>
                  </div>
                </button>

                {/* Separate sibling info & favorite buttons (no nested buttons!) */}
                <div className="flex items-center gap-0.5 shrink-0">
                  <button
                    type="button"
                    onClick={() => {
                      triggerHaptic('tap', customization.hapticsEnabled);
                      setInfoGameMode(game.id);
                    }}
                    aria-label={`Gameplay info and rules for ${game.title}`}
                    title="Gameplay Info & Rules"
                    className="p-1.5 text-emerald-100/70 hover:text-[#EED27E] cursor-pointer"
                  >
                    <BookOpen className="w-4 h-4" />
                  </button>
                  <button
                    type="button"
                    onClick={() => onToggleFavoriteGame(game.id)}
                    aria-label={`Favorite ${game.title}`}
                    className="p-1.5 text-[#EED27E]/70 hover:text-[#EED27E] cursor-pointer"
                  >
                    <Star className={`w-4 h-4 ${isFav ? 'fill-[#EED27E] text-[#EED27E]' : ''}`} />
                  </button>
                </div>
              </div>
            );
          })}
        </div>

        {filteredGames.length === 0 && (
          <div className="p-6 text-center text-xs text-emerald-100/70 border border-dashed border-[#C9A44C]/35 rounded-2xl">
            No matching games found. Clear your search or switch to All.
          </div>
        )}

        {/* Quick Table Launch & AI Opponents Dock */}
        <section className="pt-2">
          <div className="relative border border-[#C9A44C]/60 rounded-2xl bg-[#072017]/90 p-4 pt-5">
            <div className="absolute -top-3 left-1/2 -translate-x-1/2 px-3.5 py-0.5 bg-[#09271D] border border-[#C9A44C]/70 rounded-lg text-[11px] font-display font-bold tracking-wider text-[#F3D785] whitespace-nowrap">
              QUICK PLAY CLUBHOUSE
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 divide-y sm:divide-y-0 sm:divide-x divide-[#C9A44C]/25">
              {/* Solo vs Toons */}
              <div className="flex flex-col items-center text-center space-y-2 pb-3 sm:pb-0 sm:pr-3">
                <div className="font-display font-bold text-xs tracking-wide text-white">
                  SOLO VS TOONS
                </div>
                <p className="text-[11px] text-emerald-100/75">
                  Play Offline Anytime · Open any game for Wi-Fi
                </p>
                <button
                  type="button"
                  onClick={() => onLaunchGame(profile.favoriteGame)}
                  className="w-full py-2.5 px-4 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] hover:brightness-105 text-[#1A1306] font-display font-bold text-xs tracking-wide shadow cursor-pointer inline-flex items-center justify-center gap-1.5"
                >
                  <Play className="w-3.5 h-3.5 fill-current" />
                  PLAY FAVORITE GAME
                </button>
              </div>

              {/* Choose Toon Opponents */}
              <div className="flex flex-col items-center text-center space-y-2 pt-3 sm:pt-0 sm:pl-3">
                <div className="font-display font-bold text-xs tracking-wide text-white">
                  TOON OPPONENTS
                </div>
                <p className="text-[11px] text-emerald-100/75">
                  Pick Difficulty & Table Rivals
                </p>
                <button
                  type="button"
                  onClick={() => onNavigateTab('opponents')}
                  className="w-full py-2.5 px-4 rounded-xl bg-white/10 hover:bg-white/15 border border-[#C9A44C]/45 text-[#F3D785] font-display font-bold text-xs tracking-wide cursor-pointer inline-flex items-center justify-center gap-1.5"
                >
                  <Users className="w-3.5 h-3.5" />
                  CHOOSE OPPONENTS
                </button>
              </div>
            </div>
          </div>
        </section>

        {/* Compact Async Turn Notice Strip (if any turns ready) */}
        {asyncMatches.length > 0 && (
          <div className="bg-[#071D15] border border-[#C9A44C]/30 rounded-xl px-3.5 py-2.5 flex items-center justify-between gap-3">
            <div className="text-xs text-emerald-100/85 truncate">
              <Info className="w-3.5 h-3.5 inline mr-1.5 text-[#EED27E]" />
              {activeTurnCount > 0
                ? `${activeTurnCount} async turn ready · vs ${asyncMatches[0].opponentName}`
                : `Async queue · ${asyncMatches.length} active matches`}
            </div>
            <button
              type="button"
              onClick={() => onResumeAsyncMatch(asyncMatches[0])}
              className="px-3 py-1 rounded-lg bg-[#EED27E]/15 border border-[#EED27E]/40 text-[#EED27E] text-xs font-semibold hover:bg-[#EED27E]/25 shrink-0 cursor-pointer"
            >
              Resume
            </button>
          </div>
        )}
        </div>
      </div>

      {/* Gameplay Info & Rules Sheet (accessible right from Lobby before playing) */}
      {infoGameMode && (
        <div
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-[2px] flex items-center justify-center p-4"
          role="dialog"
          aria-modal="true"
          aria-label={`${GAME_RULES_MAP[infoGameMode].title} gameplay info and rules`}
        >
          <div className="bg-[#0D2E23] border border-[#EED27E]/60 text-white rounded-2xl p-5 sm:p-6 max-w-md w-full space-y-4 shadow-2xl max-h-[88vh] overflow-y-auto">
            <div className="flex items-start justify-between gap-3 border-b border-white/10 pb-3">
              <div className="min-w-0">
                <p className="text-xs font-semibold text-[#EED27E]">
                  {getOrientationTag(infoGameMode, requestedPlayers)}
                </p>
                <h3 className="font-display text-lg font-bold truncate">
                  {GAME_RULES_MAP[infoGameMode].title}
                </h3>
                {GAME_RULES_MAP[infoGameMode].origin && (
                  <p className="text-[11px] text-emerald-100/85 mt-0.5">
                    <span className="font-semibold text-[#F3D785]">Origin / From: </span>
                    {GAME_RULES_MAP[infoGameMode].origin}
                  </p>
                )}
              </div>
              <button
                type="button"
                onClick={() => setInfoGameMode(null)}
                aria-label="Close gameplay rules"
                className="p-1.5 text-slate-300 hover:text-white cursor-pointer shrink-0"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="space-y-1.5">
              <div className="text-xs font-semibold text-[#F3D785]">Objective</div>
              <p className="text-xs text-emerald-50/90 leading-relaxed">
                {GAME_RULES_MAP[infoGameMode].goal}
              </p>
            </div>

            {(GAME_RULES_MAP[infoGameMode].setupNote || GAME_RULES_MAP[infoGameMode].scoringNote) && (
              <div className="space-y-1 text-xs bg-black/25 border border-white/10 rounded-xl p-3">
                {GAME_RULES_MAP[infoGameMode].setupNote && (
                  <p className="text-emerald-100/85">
                    <span className="font-semibold text-white">Deck & Seats: </span>
                    {GAME_RULES_MAP[infoGameMode].setupNote}
                  </p>
                )}
                {GAME_RULES_MAP[infoGameMode].scoringNote && (
                  <p className="text-emerald-100/85">
                    <span className="font-semibold text-white">Scoring: </span>
                    {GAME_RULES_MAP[infoGameMode].scoringNote}
                  </p>
                )}
              </div>
            )}

            <div className="space-y-1.5">
              <div className="text-xs font-semibold text-[#F3D785]">Gameplay Rules</div>
              <ul className="space-y-1.5 text-xs text-emerald-100/85">
                {GAME_RULES_MAP[infoGameMode].rules.map((rule, idx) => (
                  <li key={idx} className="flex items-start gap-2">
                    <span className="font-bold text-[#EED27E] tabular-nums">{idx + 1}.</span>
                    <span>{rule}</span>
                  </li>
                ))}
              </ul>
            </div>

            <div className="space-y-2 pt-1 border-t border-white/10">
              <div className="text-xs font-semibold text-[#F3D785]">Touch Controls</div>
              <div className="grid gap-1.5 text-xs">
                <div className="bg-black/30 border border-white/10 rounded-xl p-2.5">
                  <span className="font-semibold text-white">Tap: </span>
                  <span className="text-emerald-100/85">{GAME_RULES_MAP[infoGameMode].gestures.tap}</span>
                </div>
                <div className="bg-black/30 border border-white/10 rounded-xl p-2.5">
                  <span className="font-semibold text-white">Slide Up: </span>
                  <span className="text-emerald-100/85">{GAME_RULES_MAP[infoGameMode].gestures.slide}</span>
                </div>
                <div className="bg-black/30 border border-white/10 rounded-xl p-2.5">
                  <span className="font-semibold text-white">Touch & Hold: </span>
                  <span className="text-emerald-100/85">{GAME_RULES_MAP[infoGameMode].gestures.hold}</span>
                </div>
              </div>
            </div>

            <div className="flex items-center gap-2.5 pt-1">
              <button
                type="button"
                onClick={() => {
                  const chosen = infoGameMode;
                  setInfoGameMode(null);
                  onLaunchGame(chosen);
                }}
                className="flex-1 py-2.5 px-4 bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer inline-flex items-center justify-center gap-1.5 whitespace-nowrap shrink-0"
              >
                <Play className="w-3.5 h-3.5 fill-current" />
                Play Now
              </button>
              <button
                type="button"
                onClick={() => setInfoGameMode(null)}
                className="py-2.5 px-4 bg-white/10 hover:bg-white/15 text-white text-xs font-semibold rounded-xl cursor-pointer whitespace-nowrap shrink-0"
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
