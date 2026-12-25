import {
  ArrowLeft,
  BookOpen,
  Hand,
  Lock,
  Menu,
  MessageSquare,
  Monitor,
  RotateCcw,
  Send,
  Smartphone,
  Volume2,
  VolumeX,
  Wifi,
  X,
} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import {GAME_RULES_MAP, describeCardInGame} from '../data/gameRules';
import {getScaledPacing} from '../utils/gamePacing';
import {
  GAME_SEAT_SPECS,
  getCharacterLine,
  getOrientationTag,
  isLandscapeRequired,
  resolveEffectivePlayers,
  type CharacterReactionCallback,
} from '../data/gameSeatConfig';
import {
  chooseSwitchBotMove,
  chooseWhistBotCard,
  getCurrentTrickWinner,
  getLegalSwitchCards,
  getLegalWhistCards,
  shouldBlackjackBotHit,
  type TrickPlay,
} from '../engine/aiBot';
import {
  type CardArrangeStyle,
  SUITS,
  SUIT_LABEL,
  SUIT_SYMBOL,
  arrangeHandByStyle,
  blackjackHandValue,
  createStandardDeck,
  shuffleDeck,
  sortHand,
} from '../engine/cards';
import type {
  AIDifficulty,
  Card,
  CharacterId,
  ChatMessage,
  DeckCustomization,
  GameMode,
  MatchStatsMeta,
  OrientationMode,
  PlayStyle,
  PlayerProfile,
  Suit,
  WifiRoom,
} from '../types/game';
import {
  playCardDeal,
  playCardSnap,
  playInvalidBuzz,
  playTrumpChime,
  triggerHaptic,
} from '../utils/feedback';
import {
  AnimatedToonCharacter,
  CHARACTER_ROSTER,
  PLAYER_TOON_ASSETS,
  TOON_MOOD_META,
  type ToonMood,
} from './AnimatedToonCharacter';
import {ClassicArcadeBoard, type ClassicArcadeMode} from './ClassicArcadeBoard';
import {ClubRegaleFeltWatermark} from './ClubRegaleFeltWatermark';
import {ExtendedSoloPartyBoard, type ExtendedSoloPartyMode} from './ExtendedSoloPartyBoard';
import {GAME_LABEL_MAP} from '../engine/gujaratRules';
import {GujaratPartyBoard, type GujaratPartyMode} from './GujaratPartyBoard';
import {GujaratTricksBoard, type GujaratTrickMode} from './GujaratTricksBoard';
import {IndianRegionalBoard, type IndianRegionalMode} from './IndianRegionalBoard';
import {AnimatedOpponentAvatar, OpponentStandee, TOON_OPPONENTS} from './OpponentAvatars';
import {CHARACTER_INFO_PROFILES, getFavoriteGameRivals} from '../data/characterProfiles';
import {ArrangeHandBar} from './ArrangeHandBar';
import {PlayingCard, getSeatEntryDirection} from './PlayingCard';
import {
  NewIndianAndTrickBoard,
  type NewIndianTrickMode,
} from './NewIndianAndTrickBoard';
import {
  NewSheddingAndRummyBoard,
  type NewSheddingRummyMode,
} from './NewSheddingAndRummyBoard';
import {SoloCasinoBoard, type SoloCasinoMode} from './SoloCasinoBoard';
import {SolitaireBoard} from './SolitaireBoard';
import {ThosoBoard} from './ThosoBoard';
import {ChataiGridBoard} from './ChataiGridBoard';
import {UnoFamilyBoard, type UnoFamilyMode} from './UnoFamilyBoard';

interface GameTableViewProps {
  gameMode: GameMode;
  difficulty: AIDifficulty;
  playStyle: PlayStyle;
  requestedPlayers: number | null;
  onChangeRequestedPlayers: (count: number | null) => void;
  profile: PlayerProfile;
  customization: DeckCustomization;
  wifiRoom: WifiRoom | null;
  onUpdateWifiRoom?: (room: WifiRoom) => void;
  onOpenWifiModal: (mode?: 'host' | 'join') => void;
  onUpdateCustomization: (next: DeckCustomization) => void;
  onMatchComplete: (won: boolean, gameMode: GameMode, chipDelta?: number, meta?: MatchStatsMeta) => void;
  onReturnLobby: () => void;
}

const FELT_BG_MAP = {
  emerald: 'bg-[#0F5132]',
  navy: 'bg-[#0A192F]',
  slate: 'bg-[#1E293B]',
  mahogany: 'bg-[#3E2723]',
};

const QUICK_CHAT = ['Good lead!', 'Nice trump!', 'Rematch?', 'Your turn'];

function gameLabel(mode: GameMode): string {
  return GAME_LABEL_MAP[mode] ?? mode;
}

function isMultiplayerGame(mode: GameMode): boolean {
  return GAME_SEAT_SPECS[mode].maxPlayers > 1;
}

function isTrickTakingMode(mode: GameMode): boolean {
  return mode === 'callbreak' || mode === 'spades' || mode === 'hearts';
}

function isGujaratTrickMode(mode: GameMode): mode is GujaratTrickMode {
  return (
    mode === 'kachuful' ||
    mode === 'mindi' ||
    mode === 'teendopaanch' ||
    mode === 'courtpiece' ||
    mode === 'twentynine'
  );
}

function isGujaratPartyMode(mode: GameMode): mode is GujaratPartyMode {
  return (
    mode === 'teenpatti' ||
    mode === 'rummy' ||
    mode === 'sattepesatta' ||
    mode === 'bhabhi' ||
    mode === 'bluff' ||
    mode === 'andarbahar' ||
    mode === 'chataay'
  );
}

function isSoloCasinoMode(mode: GameMode): mode is SoloCasinoMode {
  return (
    mode === 'spider' ||
    mode === 'freecell' ||
    mode === 'pyramid' ||
    mode === 'holdem' ||
    mode === 'baccarat' ||
    mode === 'videopoker'
  );
}

function isClassicArcadeMode(mode: GameMode): mode is ClassicArcadeMode {
  return (
    mode === 'ginrummy' ||
    mode === 'president' ||
    mode === 'euchre' ||
    mode === 'donkey' ||
    mode === 'speed' ||
    mode === 'war' ||
    mode === 'slapjack'
  );
}

function isUnoFamilyMode(mode: GameMode): mode is UnoFamilyMode {
  return mode === 'uno' || mode === 'gofish' || mode === 'oldmaid' || mode === 'thirtyone';
}

function isExtendedSoloPartyMode(mode: GameMode): mode is ExtendedSoloPartyMode {
  return (
    mode === 'tripeaks' ||
    mode === 'golf' ||
    mode === 'memory' ||
    mode === 'highlow' ||
    mode === 'snap' ||
    mode === 'spoons'
  );
}

function isIndianRegionalMode(mode: GameMode): mode is IndianRegionalMode {
  return (
    mode === 'saataath' ||
    mode === 'twentyeight' ||
    mode === 'fiftysix' ||
    mode === 'hazari' ||
    mode === 'gulamchor' ||
    mode === 'marriage21' ||
    mode === 'mangatha' ||
    mode === 'chokdi'
  );
}

function isNewIndianTrickMode(mode: GameMode): mode is NewIndianTrickMode {
  return (
    mode === 'kaaliteeri' ||
    mode === 'seep' ||
    mode === 'bidwhist' ||
    mode === 'minibridge' ||
    mode === 'sevenupdown' ||
    mode === 'threecardpoker' ||
    mode === 'omaha'
  );
}

function isNewSheddingRummyMode(mode: GameMode): mode is NewSheddingRummyMode {
  return (
    mode === 'palace' ||
    mode === 'bigtwo' ||
    mode === 'yaniv' ||
    mode === 'cribbage' ||
    mode === 'contractrummy' ||
    mode === 'canasta'
  );
}

export function GameTableView({
  gameMode,
  difficulty,
  playStyle,
  requestedPlayers,
  onChangeRequestedPlayers,
  profile,
  customization,
  wifiRoom,
  onUpdateWifiRoom,
  onOpenWifiModal,
  onUpdateCustomization,
  onMatchComplete,
  onReturnLobby,
}: GameTableViewProps) {
  const effectivePlayers = resolveEffectivePlayers(gameMode, requestedPlayers);
  const landscapeOnly = isLandscapeRequired(gameMode, requestedPlayers);
  const seatSpec = GAME_SEAT_SPECS[gameMode];
  const [orientation, setOrientation] = useState<OrientationMode>(() =>
    landscapeOnly ? 'landscape' : 'portrait',
  );
  const [chatOpen, setChatOpen] = useState(false);
  const [tableMenuOpen, setTableMenuOpen] = useState(false);
  const [chatDraft, setChatDraft] = useState('');
  const [messages, setMessages] = useState<ChatMessage[]>(() =>
    wifiRoom?.messages?.length
      ? wifiRoom.messages
      : [
          {
            id: 'welcome-1',
            sender: 'Table Dealer',
            text: `Table ready for ${gameLabel(gameMode)}.`,
            timestamp: Date.now(),
          },
        ],
  );
  const [hapticPulseText, setHapticPulseText] = useState<string | null>(null);
  const [rulesOpen, setRulesOpen] = useState(false);
  const [easyConfirmMode, setEasyConfirmMode] = useState<'one_tap' | 'confirm'>('one_tap');
  const [selectedCardId, setSelectedCardId] = useState<string | null>(null);
  const [heldRuleNote, setHeldRuleNote] = useState<string | null>(null);
  const [isSlidingToPlay, setIsSlidingToPlay] = useState(false);
  const [gujaratResetSignal, setGujaratResetSignal] = useState(0);
  const [arrangeStyle, setArrangeStyle] = useState<CardArrangeStyle>('color');

  const [gameOverInfo, setGameOverInfo] = useState<{
    won: boolean;
    headline: string;
    detail: string;
  } | null>(null);
  const [eventMood, setEventMood] = useState<ToonMood | null>(null);
  const [emoteBubble, setEmoteBubble] = useState<string | null>(null);
  const [rivalSeatReactions, setRivalSeatReactions] = useState<
    Record<number, {mood: ToonMood; line: string | null}>
  >({});
  const [lastMatchWon, setLastMatchWon] = useState<boolean | null>(null);
  const emoteTimerRef = useRef<number | null>(null);
  const rivalTimerRef = useRef<number | null>(null);
  const lastSyncedMoodRef = useRef<ToonMood | null>(null);

  // Trick-taking state (Call Break, Spades, Hearts)
  const [trickHands, setTrickHands] = useState<Card[][]>([[], [], [], []]);
  const [tricksWon, setTricksWon] = useState<number[]>([0, 0, 0, 0]);
  const [heartsPoints, setHeartsPoints] = useState<number[]>([0, 0, 0, 0]);
  const [trumpSuit, setTrumpSuit] = useState<Suit>('spades');
  const [trickTurn, setTrickTurn] = useState<number>(0);
  const [currentTrick, setCurrentTrick] = useState<TrickPlay[]>([]);
  const [playedHistory, setPlayedHistory] = useState<Card[]>([]);
  const [trickBanner, setTrickBanner] = useState<string>('Your lead. Select any card.');

  // Crazy 8s state
  const [switchHands, setSwitchHands] = useState<Card[][]>([]);
  const [switchDeck, setSwitchDeck] = useState<Card[]>([]);
  const [switchDiscard, setSwitchDiscard] = useState<Card[]>([]);
  const [switchActiveSuit, setSwitchActiveSuit] = useState<Suit>('spades');
  const [switchTurn, setSwitchTurn] = useState<number>(0);
  const [switchDirection, setSwitchDirection] = useState<1 | -1>(1);
  const [switchBanner, setSwitchBanner] = useState<string>('Match suit, rank, or play a Wild 8.');
  const [switchLastPlay, setSwitchLastPlay] = useState<{seat: number; cardId: string; label: string} | null>(null);
  const [pendingWildCard, setPendingWildCard] = useState<Card | null>(null);

  // Blackjack 21 state
  const [bjDeck, setBjDeck] = useState<Card[]>([]);
  const [bjPlayer, setBjPlayer] = useState<Card[]>([]);
  const [bjDealer, setBjDealer] = useState<Card[]>([]);
  const [bjDealerRevealed, setBjDealerRevealed] = useState(false);
  const [bjBet, setBjBet] = useState(50);
  const [bjPhase, setBjPhase] = useState<'player' | 'done'>('player');
  const [bjBanner, setBjBanner] = useState<string>('Hit, Stand, or Double Down.');

  const timerRef = useRef<number | null>(null);

  const clearScheduledTimer = () => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  };

  const triggerEnvironmentMood = (mood: ToonMood, customLine?: string) => {
    if (emoteTimerRef.current !== null) {
      window.clearTimeout(emoteTimerRef.current);
    }
    setEventMood(mood);
    const fallbackLine =
      mood === 'happy'
        ? getCharacterLine(profile.selectedCharacter, 'win')
        : mood === 'shock'
          ? getCharacterLine(profile.selectedCharacter, 'shock_hit')
          : mood === 'think'
            ? getCharacterLine(profile.selectedCharacter, 'turn_hesitate')
            : getCharacterLine(profile.selectedCharacter, 'idle');
    setEmoteBubble(customLine ?? fallbackLine);
    emoteTimerRef.current = window.setTimeout(() => {
      setEventMood(null);
      setEmoteBubble(null);
    }, 2200);
  };

  const triggerRivalReaction = (
    line: string | null,
    mood: ToonMood = 'happy',
    seatIndex = 1,
  ) => {
    if (rivalTimerRef.current !== null) {
      window.clearTimeout(rivalTimerRef.current);
    }
    setRivalSeatReactions((prev) => ({
      ...prev,
      [seatIndex]: {mood, line},
    }));
    rivalTimerRef.current = window.setTimeout(() => {
      setRivalSeatReactions({});
    }, 2200);
  };

  const handleCharacterReact: CharacterReactionCallback = (
    mood,
    speechText,
    rivalLine,
    rivalMood,
    targetSeatIndex,
  ) => {
    triggerEnvironmentMood(mood, speechText);
    if (rivalLine || rivalMood) {
      const inferredRivalMood: ToonMood =
        rivalMood ?? (mood === 'shock' ? 'happy' : mood === 'happy' ? 'shock' : 'think');
      triggerRivalReaction(rivalLine ?? null, inferredRivalMood, targetSeatIndex ?? 1);
    }
  };

  useEffect(() => {
    if (landscapeOnly) {
      if (orientation !== 'landscape') setOrientation('landscape');
    } else if (orientation === 'auto') {
      setOrientation('portrait');
    }
    const scrOrientation = (window.screen as unknown as {
      orientation?: {lock?: (mode: string) => Promise<void>; unlock?: () => void};
    })?.orientation;
    if (landscapeOnly) {
      scrOrientation?.lock?.('landscape').catch(() => {});
    } else {
      try {
        scrOrientation?.unlock?.();
      } catch {
        // Unsupported unlock
      }
    }
    return () => {
      try {
        scrOrientation?.unlock?.();
      } catch {
        // Unsupported unlock
      }
    };
  }, [landscapeOnly, gameMode, effectivePlayers, orientation]);

  useEffect(() => {
    const handleDeckhouseBack = (e: Event) => {
      if (rulesOpen) {
        setRulesOpen(false);
        e.preventDefault();
      } else if (heldRuleNote) {
        setHeldRuleNote(null);
        e.preventDefault();
      } else if (chatOpen) {
        setChatOpen(false);
        e.preventDefault();
      }
    };
    window.addEventListener('deckhouse:back', handleDeckhouseBack);
    return () => window.removeEventListener('deckhouse:back', handleDeckhouseBack);
  }, [rulesOpen, heldRuleNote, chatOpen]);

  useEffect(() => {
    return () => {
      if (emoteTimerRef.current !== null) {
        window.clearTimeout(emoteTimerRef.current);
      }
      if (rivalTimerRef.current !== null) {
        window.clearTimeout(rivalTimerRef.current);
      }
    };
  }, []);

  const lastPlayerMoveMsRef = useRef<number>(0);
  const turnMsTotalRef = useRef<number>(0);
  const turnCountRef = useRef<number>(0);

  useEffect(() => {
    lastPlayerMoveMsRef.current = 0;
    turnMsTotalRef.current = 0;
    turnCountRef.current = 0;
  }, [gameMode]);

  const handlePlayerPointerCapture = () => {
    const now = performance.now();
    if (lastPlayerMoveMsRef.current > 0) {
      const delta = now - lastPlayerMoveMsRef.current;
      if (delta >= 300 && delta <= 15000) {
        turnMsTotalRef.current += delta;
        turnCountRef.current += 1;
      }
    }
    lastPlayerMoveMsRef.current = now;
  };

  const consumeTurnMeta = (isDraw = false): MatchStatsMeta => {
    const meta: MatchStatsMeta = {
      isDraw,
      turnMsTotal: Math.round(turnMsTotalRef.current),
      turnCount: turnCountRef.current,
    };
    lastPlayerMoveMsRef.current = 0;
    turnMsTotalRef.current = 0;
    turnCountRef.current = 0;
    return meta;
  };

  const handleBoardMatchComplete = (won: boolean, mode: GameMode, chipDelta?: number) => {
    setLastMatchWon(won);
    triggerEnvironmentMood(
      won ? 'happy' : 'shock',
      getCharacterLine(profile.selectedCharacter, won ? 'victory' : 'defeat'),
    );
    if (effectivePlayers > 1) {
      triggerRivalReaction(
        won ? 'Well played!' : 'Took this round!',
        won ? 'shock' : 'happy',
        1,
      );
    }
    onMatchComplete(won, mode, chipDelta, consumeTurnMeta(false));
  };

  const pulseFeedback = (label: string, kind: 'tap' | 'deal' | 'win' | 'error') => {
    triggerHaptic(kind, customization.hapticsEnabled);
    if (kind === 'win') {
      triggerEnvironmentMood('happy', label || getCharacterLine(profile.selectedCharacter, 'win'));
    } else if (kind === 'error') {
      triggerEnvironmentMood('shock', label || getCharacterLine(profile.selectedCharacter, 'shock_hit'));
    }
    if (customization.hapticsEnabled) {
      setHapticPulseText(label);
      window.setTimeout(() => setHapticPulseText((cur) => (cur === label ? null : cur)), 650);
    }
  };

  const defaultByteOpponent = TOON_OPPONENTS[0];
  const remoteWifiSeats = wifiRoom
    ? wifiRoom.players.filter((p) => p.id !== profile.id)
    : [];

  const signatureRivalIds = getFavoriteGameRivals(gameMode, profile.selectedCharacter);
  const fullRosterPool: CharacterId[] = ['card_kid', 'fouji', 'kano', 'vm', 'munnabhai', 'jesal', 'byte'];
  const fallbackRivalIds = fullRosterPool.filter(
    (id) => id !== profile.selectedCharacter && !signatureRivalIds.includes(id),
  );
  const orderedRivalPool = [...signatureRivalIds, ...fallbackRivalIds];

  const tableOpponents = Array.from({length: Math.max(0, effectivePlayers - 1)}, (_, i) => {
    const wifiSeat = remoteWifiSeats[i];
    const rivalId = orderedRivalPool[i % orderedRivalPool.length] ?? 'byte';
    const rivalInfo = CHARACTER_INFO_PROFILES[rivalId] ?? CHARACTER_INFO_PROFILES.byte;
    const customName = wifiSeat?.name ?? rivalInfo.name;
    return {
      ...defaultByteOpponent,
      id: 'byte' as const,
      accentColor: rivalInfo.accentColor,
      role: rivalInfo.role,
      avatarId: wifiSeat?.avatarId ?? rivalId,
      remoteMood: wifiSeat?.mood ?? null,
      isHumanWifi: Boolean(wifiSeat && !wifiSeat.isBot),
      name: customName,
      seatIndex: i + 1,
    };
  });

  const seatLabels = (() => {
    if (isTrickTakingMode(gameMode)) {
      if (wifiRoom && wifiRoom.players.length > 0) {
        return [
          profile.name,
          wifiRoom.players[1]?.name ?? tableOpponents[0]?.name ?? defaultByteOpponent.name,
          wifiRoom.players[2]?.name ?? tableOpponents[1]?.name ?? defaultByteOpponent.name,
          wifiRoom.players[3]?.name ?? tableOpponents[2]?.name ?? defaultByteOpponent.name,
        ];
      }
      return [
        profile.name,
        tableOpponents[0]?.name ?? defaultByteOpponent.name,
        tableOpponents[1]?.name ?? defaultByteOpponent.name,
        tableOpponents[2]?.name ?? defaultByteOpponent.name,
      ];
    }
    const targetCount =
      gameMode === 'crazy8s'
        ? Math.max(2, Math.min(4, effectivePlayers))
        : Math.max(2, effectivePlayers);
    const names = [profile.name];
    for (let i = 1; i < targetCount; i++) {
      names.push(
        wifiRoom?.players[i]?.name ??
          tableOpponents[i - 1]?.name ??
          CHARACTER_INFO_PROFILES[orderedRivalPool[(i - 1) % orderedRivalPool.length] ?? 'byte'].name,
      );
    }
    return names;
  })();

  const dealNewMatch = () => {
    clearScheduledTimer();
    setGameOverInfo(null);
    setLastMatchWon(null);
    setPendingWildCard(null);
    setSelectedCardId(null);
    setHeldRuleNote(null);
    setIsSlidingToPlay(false);
    setGujaratResetSignal((n) => n + 1);
    pulseFeedback('Deck Dealt', 'deal');
    for (let i = 0; i < 4; i++) {
      playCardDeal(customization.soundEnabled, i);
    }

    const deck = shuffleDeck(createStandardDeck());

    if (isTrickTakingMode(gameMode)) {
      const hands: Card[][] = [
        sortHand(deck.slice(0, 13)),
        sortHand(deck.slice(13, 26)),
        sortHand(deck.slice(26, 39)),
        sortHand(deck.slice(39, 52)),
      ];
      const trump: Suit =
        gameMode === 'spades' || gameMode === 'callbreak' ? 'spades' : 'clubs';
      setTrickHands(hands);
      setTricksWon([0, 0, 0, 0]);
      setHeartsPoints([0, 0, 0, 0]);
      setTrumpSuit(trump);
      setTrickTurn(0);
      setCurrentTrick([]);
      setPlayedHistory([]);
      setTrickBanner(
        gameMode === 'hearts'
          ? 'Avoid Hearts (1 pt) and Q♠ (13 pts). Your lead.'
          : `Spades (♠) are Trump. Your lead.`,
      );
    } else if (gameMode === 'crazy8s') {
      const count = Math.max(2, Math.min(4, effectivePlayers));
      const hands: Card[][] = [];
      let cursor = 0;
      for (let p = 0; p < count; p++) {
        hands.push(sortHand(deck.slice(cursor, cursor + 7)));
        cursor += 7;
      }
      let starterIdx = cursor;
      while (starterIdx < deck.length - 1 && deck[starterIdx].rank === '8') {
        starterIdx++;
      }
      const starter = deck[starterIdx];
      const remaining = [...deck.slice(cursor, starterIdx), ...deck.slice(starterIdx + 1)];
      setSwitchHands(hands);
      setSwitchDeck(remaining);
      setSwitchDiscard([starter]);
      setSwitchActiveSuit(starter.suit);
      setSwitchTurn(0);
      setSwitchDirection(1);
      setSwitchLastPlay(null);
      setSwitchBanner(`Starter ${starter.rank}${SUIT_SYMBOL[starter.suit]}. Your turn.`);
    } else if (gameMode === 'blackjack') {
      setBjPlayer([deck[0], deck[2]]);
      setBjDealer([deck[1], deck[3]]);
      setBjDeck(deck.slice(4));
      setBjDealerRevealed(false);
      setBjBet(50);
      setBjPhase('player');
      setBjBanner('Stake 50 chips · Hit, Stand, or Double Down.');
    }
  };

  useEffect(() => {
    dealNewMatch();
    return () => clearScheduledTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, effectivePlayers, difficulty]);

  // Poll Wi-Fi room chat, avatars, and public player moods if connected
  useEffect(() => {
    if (!wifiRoom) return;
    const interval = window.setInterval(async () => {
      try {
        const res = await fetch(`/api/rooms/${wifiRoom.code}`);
        if (res.ok) {
          const data = await res.json();
          if (data.room) {
            if (data.room.messages) setMessages(data.room.messages);
            onUpdateWifiRoom?.(data.room);
          }
        }
      } catch {
        // Offline fallback
      }
    }, 2500);
    return () => window.clearInterval(interval);
  }, [wifiRoom, onUpdateWifiRoom]);

  // Trick-taking bot loop
  useEffect(() => {
    if (!isTrickTakingMode(gameMode) || gameOverInfo) return;
    if (trickTurn === 0 && currentTrick.length < 4) return;

    if (currentTrick.length === 4) {
      timerRef.current = window.setTimeout(() => {
        const effectiveTrump = gameMode === 'hearts' ? currentTrick[0].card.suit : trumpSuit;
        const winner = getCurrentTrickWinner(currentTrick, effectiveTrump);
        const winnerSeat = winner ? winner.seatIndex : 0;

        const nextTricks = [...tricksWon];
        nextTricks[winnerSeat] += 1;
        setTricksWon(nextTricks);

        let trickPts = 0;
        if (gameMode === 'hearts') {
          currentTrick.forEach((p) => {
            if (p.card.suit === 'hearts') trickPts += 1;
            if (p.card.suit === 'spades' && p.card.rank === 'Q') trickPts += 13;
          });
        }
        const nextHearts = [...heartsPoints];
        nextHearts[winnerSeat] += trickPts;
        setHeartsPoints(nextHearts);
        setCurrentTrick([]);

        const totalPlayed = nextTricks.reduce((a, b) => a + b, 0);
        if (totalPlayed >= 13) {
          let won = false;
          let headline = '';
          let detail = '';

          if (gameMode === 'hearts') {
            const minPts = Math.min(...nextHearts);
            won = nextHearts[0] === minPts;
            headline = won ? 'Lowest Penalty Score!' : 'Round Complete';
            detail = `Your penalty points: ${nextHearts[0]} (Lowest table score: ${minPts}).`;
          } else if (gameMode === 'spades') {
            const yourTeam = nextTricks[0] + nextTricks[2];
            const oppTeam = nextTricks[1] + nextTricks[3];
            won = yourTeam >= oppTeam;
            headline = won ? 'Partnership Victory' : 'Opponents Take the Hand';
            detail = `You & ${seatLabels[2]} took ${yourTeam} tricks vs ${oppTeam}.`;
          } else {
            const maxTricks = Math.max(...nextTricks);
            won = nextTricks[0] === maxTricks;
            headline = won ? 'Call Break Winner' : `${seatLabels[nextTricks.indexOf(maxTricks)]} Wins`;
            detail = `You won ${nextTricks[0]} of 13 tricks.`;
          }

          playTrumpChime(customization.soundEnabled);
          pulseFeedback(won ? 'Victory' : 'Round Complete', 'win');
          onMatchComplete(won, gameMode, 0, consumeTurnMeta(false));
          setGameOverInfo({won, headline, detail});
        } else {
          setTrickTurn(winnerSeat);
          setTrickBanner(`${seatLabels[winnerSeat]} won the trick and leads next.`);
          if (winnerSeat === 0) {
            playTrumpChime(customization.soundEnabled);
            handleCharacterReact(
              'happy',
              getCharacterLine(profile.selectedCharacter, 'win'),
              'Strong play!',
              'shock',
              1,
            );
          } else if (gameMode === 'hearts' && trickPts >= 5) {
            handleCharacterReact(
              'shock',
              getCharacterLine(profile.selectedCharacter, 'shock_hit'),
              'Enjoy the Hearts!',
              'happy',
              winnerSeat,
            );
          } else {
            triggerRivalReaction('Mine!', 'happy', winnerSeat);
          }
        }
      }, getScaledPacing(gameMode, customization).penaltyHoldMs);
      return () => clearScheduledTimer();
    }

    timerRef.current = window.setTimeout(() => {
      const hand = trickHands[trickTurn];
      if (!hand || hand.length === 0) return;
      const effectiveTrump = gameMode === 'hearts' ? (currentTrick[0]?.card.suit ?? 'clubs') : trumpSuit;
      const decision = chooseWhistBotCard(
        hand,
        currentTrick,
        effectiveTrump,
        playedHistory,
        difficulty,
      );
      playCardSnap(customization.soundEnabled);
      setTrickHands((prev) =>
        prev.map((h, i) => (i === trickTurn ? h.filter((c) => c.id !== decision.card.id) : h)),
      );
      setCurrentTrick((prev) => [...prev, {seatIndex: trickTurn, card: decision.card}]);
      setPlayedHistory((prev) => [...prev, decision.card]);
      setTrickBanner(
        `${seatLabels[trickTurn]} played ${decision.card.rank}${SUIT_SYMBOL[decision.card.suit]}`,
      );
      setTrickTurn((trickTurn + 1) % 4);
    }, getScaledPacing(gameMode, customization).thinkMs);

    return () => clearScheduledTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, trickTurn, currentTrick.length, gameOverInfo, customization.tableSpeed, customization.pauseOnAction]);

  // Crazy 8s bot loop
  useEffect(() => {
    if (gameMode !== 'crazy8s' || gameOverInfo || pendingWildCard) return;
    if (switchTurn === 0) return;

    timerRef.current = window.setTimeout(() => {
      const count = switchHands.length;
      if (count === 0) return;
      const hand = switchHands[switchTurn];
      const topCard = switchDiscard[switchDiscard.length - 1];
      if (!hand || !topCard) return;

      const nextSeat = (switchTurn + switchDirection + count) % count;
      const move = chooseSwitchBotMove(
        hand,
        topCard,
        switchActiveSuit,
        switchHands[nextSeat]?.length ?? 5,
        difficulty,
      );

      if (!move.card) {
        const deckCopy = [...switchDeck];
        let drawn = deckCopy.shift();
        let nextDiscard = switchDiscard;
        if (!drawn && switchDiscard.length > 1) {
          const top = switchDiscard[switchDiscard.length - 1];
          const recycled = shuffleDeck(switchDiscard.slice(0, -1));
          drawn = recycled.shift();
          deckCopy.push(...recycled);
          nextDiscard = [top];
        }
        if (drawn) {
          setSwitchHands((prev) =>
            prev.map((h, idx) => (idx === switchTurn ? sortHand([...h, drawn!]) : h)),
          );
          setSwitchDeck(deckCopy);
          setSwitchDiscard(nextDiscard);
          playCardDeal(customization.soundEnabled, 0);
        }
        setSwitchBanner(`${seatLabels[switchTurn]} drew 1 card.`);
        setSwitchTurn(nextSeat);
        return;
      }

      const played = move.card;
      playCardSnap(customization.soundEnabled);
      const updatedHands = switchHands.map((h, idx) =>
        idx === switchTurn ? h.filter((c) => c.id !== played.id) : h,
      );
      setSwitchHands(updatedHands);
      setSwitchDiscard((prev) => [...prev, played]);
      setSwitchActiveSuit(move.declaredSuit);
      setSwitchLastPlay({
        seat: switchTurn,
        cardId: played.id,
        label: `Played by ${seatLabels[switchTurn]}`,
      });

      if (updatedHands[switchTurn].length === 0) {
        onMatchComplete(false, 'crazy8s', 0, consumeTurnMeta(false));
        setGameOverInfo({
          won: false,
          headline: `${seatLabels[switchTurn]} Cleared Their Hand`,
          detail: `Final card: ${played.rank}${SUIT_SYMBOL[played.suit]}.`,
        });
        return;
      }

      let targetDirection = switchDirection;
      let step = 1;
      let extraNote = move.reason;

      if (played.rank === 'Q' && count > 2) {
        targetDirection = (switchDirection * -1) as 1 | -1;
        setSwitchDirection(targetDirection);
        extraNote = 'Direction reversed.';
      } else if (played.rank === 'J') {
        step = 2;
        extraNote = 'Next seat skipped.';
        if ((switchTurn + targetDirection + count) % count === 0) {
          handleCharacterReact('shock', 'Skipped!', 'Your turn skipped!', 'happy', switchTurn);
        }
      } else if (played.rank === '2') {
        const victim = (switchTurn + targetDirection + count) % count;
        const deckCopy = [...switchDeck];
        const penalty = deckCopy.splice(0, 2);
        updatedHands[victim] = sortHand([...updatedHands[victim], ...penalty]);
        setSwitchHands([...updatedHands]);
        setSwitchDeck(deckCopy);
        step = 2;
        extraNote = `${seatLabels[victim]} drew 2 cards.`;
        if (victim === 0) {
          handleCharacterReact('shock', 'Draw 2 hit!', 'Haha, draw two!', 'happy', switchTurn);
        } else {
          triggerRivalReaction('Oof +2!', 'shock', victim);
        }
      }

      const followingSeat = (switchTurn + targetDirection * step + count * 2) % count;
      setSwitchBanner(
        `${seatLabels[switchTurn]} played ${played.rank}${SUIT_SYMBOL[played.suit]} · ${extraNote}`,
      );
      setSwitchTurn(followingSeat);
    }, getScaledPacing('crazy8s', customization).thinkMs);

    return () => clearScheduledTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, switchTurn, gameOverInfo, pendingWildCard, customization.tableSpeed, customization.pauseOnAction]);

  const handlePlayTrickCard = (card: Card) => {
    if (trickTurn !== 0 || currentTrick.length >= 4 || gameOverInfo) return;
    const leadSuit = currentTrick.length > 0 ? currentTrick[0].card.suit : null;
    const legal = getLegalWhistCards(trickHands[0], leadSuit);
    if (!legal.some((c) => c.id === card.id)) {
      playInvalidBuzz(customization.soundEnabled);
      pulseFeedback('Must follow suit', 'error');
      return;
    }

    playCardSnap(customization.soundEnabled);
    pulseFeedback('Card Played', 'tap');
    setSelectedCardId(null);
    setHeldRuleNote(null);
    setTrickHands((prev) => prev.map((h, i) => (i === 0 ? h.filter((c) => c.id !== card.id) : h)));
    setCurrentTrick((prev) => [...prev, {seatIndex: 0, card}]);
    setPlayedHistory((prev) => [...prev, card]);
    setTrickTurn(1);
    setTrickBanner(`You played ${card.rank}${SUIT_SYMBOL[card.suit]}.`);
  };

  const handleEasyCardTap = (
    card: Card,
    isTurn: boolean,
    isLegal: boolean,
    playFn: (target: Card) => void,
  ) => {
    setHeldRuleNote(null);
    if (isTurn && isLegal && easyConfirmMode === 'confirm' && selectedCardId !== card.id) {
      setSelectedCardId(card.id);
      pulseFeedback('Selected · Tap Again or Slide Up', 'tap');
      return;
    }
    setSelectedCardId(null);
    playFn(card);
  };

  const executeSwitchCard = (card: Card, declaredSuit: Suit) => {
    const count = switchHands.length;
    playCardSnap(customization.soundEnabled);
    pulseFeedback('Card Shed', 'tap');

    const updatedHands = switchHands.map((h, i) =>
      i === 0 ? h.filter((c) => c.id !== card.id) : h,
    );
    setSwitchHands(updatedHands);
    setSwitchDiscard((prev) => [...prev, card]);
    setSwitchActiveSuit(declaredSuit);
    setSwitchLastPlay({
      seat: 0,
      cardId: card.id,
      label: `Played by ${profile.name}`,
    });

    if (updatedHands[0].length === 0) {
      playTrumpChime(customization.soundEnabled);
      pulseFeedback('Hand Cleared!', 'win');
      onMatchComplete(true, 'crazy8s', 0, consumeTurnMeta(false));
      setGameOverInfo({
        won: true,
        headline: 'You Cleared Your Hand',
        detail: `Finished with ${card.rank}${SUIT_SYMBOL[card.suit]}.`,
      });
      return;
    }

    let nextDir = switchDirection;
    let step = 1;
    let msg = `You played ${card.rank}${SUIT_SYMBOL[card.suit]}.`;

    if (card.rank === '8') {
      msg = `Wild 8 played · Suit is now ${SUIT_LABEL[declaredSuit]}.`;
      handleCharacterReact('happy', `Wild ${SUIT_SYMBOL[declaredSuit]}!`, 'Bold suit swap!', 'shock', 1);
    } else if (card.rank === 'Q' && count > 2) {
      nextDir = (switchDirection * -1) as 1 | -1;
      setSwitchDirection(nextDir);
      msg = 'Queen played · Turn direction reversed.';
    } else if (card.rank === 'J') {
      step = 2;
      msg = 'Jack played · Next player skipped.';
      const skippedSeat = (0 + nextDir + count) % count;
      handleCharacterReact('happy', 'Skipped!', 'Hey!', 'shock', skippedSeat);
    } else if (card.rank === '2') {
      const victim = (0 + nextDir + count) % count;
      const deckCopy = [...switchDeck];
      const penalty = deckCopy.splice(0, 2);
      updatedHands[victim] = sortHand([...updatedHands[victim], ...penalty]);
      setSwitchHands([...updatedHands]);
      setSwitchDeck(deckCopy);
      step = 2;
      msg = `Draw-2 · ${seatLabels[victim]} took 2 cards.`;
      handleCharacterReact('happy', 'Draw 2!', 'Ouch!', 'shock', victim);
    }

    const nextSeat = (0 + nextDir * step + count * 2) % count;
    setSwitchBanner(msg);
    setSwitchTurn(nextSeat);
  };

  const handlePlaySwitchCard = (card: Card) => {
    if (switchTurn !== 0 || gameOverInfo || pendingWildCard) return;
    const topCard = switchDiscard[switchDiscard.length - 1];
    const legal = getLegalSwitchCards(switchHands[0], topCard, switchActiveSuit);
    if (!legal.some((c) => c.id === card.id)) {
      playInvalidBuzz(customization.soundEnabled);
      pulseFeedback('Does not match', 'error');
      return;
    }
    if (card.rank === '8') {
      setPendingWildCard(card);
      return;
    }
    executeSwitchCard(card, card.suit);
  };

  const handleSwitchDraw = () => {
    if (switchTurn !== 0 || gameOverInfo || pendingWildCard) return;
    const deckCopy = [...switchDeck];
    let drawn = deckCopy.shift();
    let nextDiscard = switchDiscard;
    if (!drawn && switchDiscard.length > 1) {
      const top = switchDiscard[switchDiscard.length - 1];
      const recycled = shuffleDeck(switchDiscard.slice(0, -1));
      drawn = recycled.shift();
      deckCopy.push(...recycled);
      nextDiscard = [top];
    }
    if (!drawn) {
      setSwitchTurn((0 + switchDirection + switchHands.length) % switchHands.length);
      return;
    }
    playCardDeal(customization.soundEnabled, 0);
    pulseFeedback('Drew 1 Card', 'tap');
    setSwitchHands((prev) =>
      prev.map((h, i) => (i === 0 ? sortHand([...h, drawn!]) : h)),
    );
    setSwitchDeck(deckCopy);
    setSwitchDiscard(nextDiscard);
    setSwitchBanner(`Drew ${drawn.rank}${SUIT_SYMBOL[drawn.suit]}.`);
    setSwitchTurn((0 + switchDirection + switchHands.length) % switchHands.length);
  };

  const resolveBlackjack = (playerCards: Card[], dealerCards: Card[], currentBet: number) => {
    const dCards = [...dealerCards];
    const dDeck = [...bjDeck];
    while (shouldBlackjackBotHit(dCards, difficulty) && dDeck.length > 0) {
      dCards.push(dDeck.shift()!);
    }
    setBjDealer(dCards);
    setBjDeck(dDeck);
    setBjDealerRevealed(true);
    setBjPhase('done');

    const pVal = blackjackHandValue(playerCards).total;
    const dVal = blackjackHandValue(dCards).total;

    let won = false;
    let headline = 'Push — Stake Returned';
    let chipDelta = 0;

    if (pVal > 21) {
      headline = 'Bust — Dealer Wins';
      chipDelta = -currentBet;
      handleCharacterReact('shock', 'Bust!', 'House wins!');
    } else if (dVal > 21 || pVal > dVal) {
      won = true;
      headline = pVal === 21 && playerCards.length === 2 ? 'Blackjack 21!' : 'Hand Won';
      chipDelta = currentBet;
      playTrumpChime(customization.soundEnabled);
      handleCharacterReact('happy', pVal === 21 ? 'Blackjack 21!' : 'Won the hand!', 'Nice hand!');
    } else if (pVal < dVal) {
      headline = `Dealer Wins (${dVal} vs ${pVal})`;
      chipDelta = -currentBet;
      handleCharacterReact('shock', 'Dealer won!', `${dVal} takes it!`);
    }

    const isPush = !won && pVal <= 21 && dVal <= 21 && pVal === dVal;
    onMatchComplete(won, 'blackjack', chipDelta, consumeTurnMeta(isPush));
    setGameOverInfo({
      won,
      headline,
      detail: `Your Total: ${pVal} · Dealer Total: ${dVal}`,
    });
  };

  const handleBjHit = (doubleDown = false) => {
    if (bjPhase !== 'player' || bjDeck.length === 0) return;
    const nextDeck = [...bjDeck];
    const drawn = nextDeck.shift()!;
    const nextPlayer = [...bjPlayer, drawn];
    const nextBet = doubleDown ? bjBet * 2 : bjBet;
    if (doubleDown) setBjBet(nextBet);
    setBjPlayer(nextPlayer);
    setBjDeck(nextDeck);
    playCardSnap(customization.soundEnabled);
    pulseFeedback(doubleDown ? 'Double Down' : 'Hit', 'tap');

    const {total} = blackjackHandValue(nextPlayer);
    if (total > 21) {
      setBjDealerRevealed(true);
      setBjPhase('done');
      handleCharacterReact('shock', `Bust ${total}!`, 'Over 21!');
      onMatchComplete(false, 'blackjack', -nextBet, consumeTurnMeta(false));
      setGameOverInfo({
        won: false,
        headline: 'Bust Over 21',
        detail: `You drew ${drawn.rank}${SUIT_SYMBOL[drawn.suit]} for ${total}.`,
      });
    } else if (doubleDown || total === 21) {
      resolveBlackjack(nextPlayer, bjDealer, nextBet);
    }
  };

  const sendChatMessage = async (textToSend?: string) => {
    const text = (textToSend ?? chatDraft).trim();
    if (!text) return;
    setChatDraft('');
    setMessages((prev) => [
      ...prev,
      {id: `chat-${Date.now()}`, sender: profile.name, text, timestamp: Date.now()},
    ]);

    if (wifiRoom) {
      try {
        await fetch(`/api/rooms/${wifiRoom.code}/chat`, {
          method: 'POST',
          headers: {'Content-Type': 'application/json'},
          body: JSON.stringify({sender: profile.name, text}),
        });
      } catch {
        // Offline
      }
    } else if (customization.aiBanterEnabled) {
      window.setTimeout(() => {
        const opp = tableOpponents[0] ?? defaultByteOpponent;
        const reply = opp.banter[Math.floor(Math.random() * opp.banter.length)];
        setMessages((prev) => [
          ...prev,
          {id: `bot-${Date.now()}`, sender: opp.name, text: reply, timestamp: Date.now()},
        ]);
      }, 650);
    }
  };

  const feltBg = FELT_BG_MAP[customization.feltTheme];
  const resolvedOrientation = landscapeOnly
    ? 'landscape'
    : orientation === 'auto'
      ? 'portrait'
      : orientation;
  const isPortraitPreview = resolvedOrientation === 'portrait';

  const isPlayerTurn =
    !gameOverInfo &&
    ((isTrickTakingMode(gameMode) && trickTurn === 0) ||
      (gameMode === 'crazy8s' && switchTurn === 0) ||
      (gameMode === 'blackjack' && bjPhase === 'player') ||
      isSlidingToPlay);

  const effectivePlayerMood: ToonMood = gameOverInfo
    ? gameOverInfo.won
      ? 'happy'
      : 'shock'
    : eventMood ?? (lastMatchWon !== null ? (lastMatchWon ? 'happy' : 'shock') : isPlayerTurn ? 'think' : 'idle');

  const perGameOv = customization.perGameSettings?.[gameMode];
  const effectiveTurnTimerOn = perGameOv?.turnTimerEnabled ?? customization.turnTimerEnabled;
  const effectiveTurnTimerSec = perGameOv?.turnTimerSeconds ?? customization.turnTimerSeconds ?? 20;

  const [turnTimeLeft, setTurnTimeLeft] = useState<number>(effectiveTurnTimerSec);

  // Automatic turn-hesitation expression trigger (pure game clock, no tap needed)
  useEffect(() => {
    if (!isPlayerTurn || gameOverInfo || eventMood !== null) return;
    const t = window.setTimeout(() => {
      setEmoteBubble(getCharacterLine(profile.selectedCharacter, 'turn_hesitate'));
    }, 3400);
    return () => window.clearTimeout(t);
  }, [isPlayerTurn, gameOverInfo, eventMood, profile.selectedCharacter]);

  // Live optional turn countdown timer (resets each player turn)
  useEffect(() => {
    const limit = effectiveTurnTimerSec;
    if (!effectiveTurnTimerOn || !isPlayerTurn || gameOverInfo) {
      setTurnTimeLeft(limit);
      return;
    }
    setTurnTimeLeft(limit);
    const id = window.setInterval(() => {
      setTurnTimeLeft((prev) => (prev > 0 ? prev - 1 : 0));
    }, 1000);
    return () => window.clearInterval(id);
  }, [effectiveTurnTimerOn, effectiveTurnTimerSec, isPlayerTurn, gameOverInfo]);

  // Sync public mood changes to Wi-Fi room (never leaks hidden cards)
  useEffect(() => {
    if (!wifiRoom || lastSyncedMoodRef.current === effectivePlayerMood) return;
    lastSyncedMoodRef.current = effectivePlayerMood;
    fetch(`/api/rooms/${wifiRoom.code}/mood`, {
      method: 'POST',
      headers: {'Content-Type': 'application/json'},
      body: JSON.stringify({playerId: profile.id, mood: effectivePlayerMood}),
    }).catch(() => {});
  }, [wifiRoom, profile.id, effectivePlayerMood]);

  const legalTrickSet = new Set(
    isTrickTakingMode(gameMode)
      ? getLegalWhistCards(
          trickHands[0] ?? [],
          currentTrick.length > 0 ? currentTrick[0].card.suit : null,
        ).map((c) => c.id)
      : [],
  );

  const legalSwitchSet = new Set(
    gameMode === 'crazy8s' && switchDiscard.length > 0
      ? getLegalSwitchCards(
          switchHands[0] ?? [],
          switchDiscard[switchDiscard.length - 1],
          switchActiveSuit,
        ).map((c) => c.id)
      : [],
  );

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 py-5 space-y-4">
      {/* Workspace Toolbar */}
      <div className="bg-[#0D2B20] border border-[#C9A44C]/35 rounded-2xl px-4 py-3 flex flex-wrap items-center justify-between gap-4">
        <div className="flex flex-wrap items-center gap-2.5 text-xs sm:text-sm">
          <button
            type="button"
            onClick={onReturnLobby}
            aria-label="Back to Lobby"
            className="px-2.5 py-1.5 rounded-lg bg-white/15 hover:bg-white/25 text-white text-xs font-bold inline-flex items-center gap-1 cursor-pointer shrink-0"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            Lobby
          </button>
          <span className="font-display font-bold text-[#F3D785]">{gameLabel(gameMode)}</span>
          <span className="text-white/25" aria-hidden="true">
            ·
          </span>
          <span className="text-emerald-100/80">
            {getOrientationTag(gameMode, requestedPlayers)}
          </span>
          <span className="text-white/25" aria-hidden="true">
            ·
          </span>
          <span className="text-emerald-100/80 capitalize">
            {playStyle === 'wifi_local' && wifiRoom
              ? `Wi-Fi ${wifiRoom.code}`
              : effectivePlayers === 1
                ? 'Solo Classic'
                : `${difficulty} AI`}
          </span>
          {hapticPulseText && (
            <>
              <span className="text-white/25" aria-hidden="true">
                ·
              </span>
              <span className="text-emerald-300 font-medium">{hapticPulseText}</span>
            </>
          )}
        </div>

        <div className="relative shrink-0">
          <button
            type="button"
            onClick={() => setTableMenuOpen((v) => !v)}
            aria-label="Table menu"
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-[#1A0F0A]/90 border border-[#EED27E]/55 text-[#EED27E] text-xs font-bold hover:border-[#EED27E] cursor-pointer"
          >
            <Menu className="w-4 h-4" />
            <span>Menu</span>
          </button>

          {tableMenuOpen && (
            <div className="absolute right-0 mt-1.5 w-60 rounded-xl bg-[#1A110B] border border-[#EED27E]/50 shadow-2xl z-40 py-1.5 text-xs space-y-1">
              {seatSpec.maxPlayers > seatSpec.minPlayers && (
                <div className="px-3 py-1.5 border-b border-white/10">
                  <div className="text-[10px] font-bold uppercase tracking-wider text-white/50 mb-1.5">
                    Players
                  </div>
                  <div className="flex flex-wrap gap-1">
                    <button
                      type="button"
                      onClick={() => {
                        onChangeRequestedPlayers(null);
                        setTableMenuOpen(false);
                      }}
                      className={`px-2 py-1 text-[11px] font-medium rounded-md cursor-pointer ${
                        requestedPlayers === null
                          ? 'bg-[#EED27E] text-[#1A1306]'
                          : 'bg-white/10 text-slate-200 hover:bg-white/15'
                      }`}
                    >
                      Auto
                    </button>
                    {(
                      seatSpec.allowedCounts ??
                      [2, 3, 4, 5, 6, 8].filter(
                        (n) => n >= seatSpec.minPlayers && n <= seatSpec.maxPlayers,
                      )
                    ).map((n) => (
                      <button
                        key={n}
                        type="button"
                        onClick={() => {
                          onChangeRequestedPlayers(n);
                          setTableMenuOpen(false);
                        }}
                        className={`px-2 py-1 text-[11px] font-medium rounded-md cursor-pointer tabular-nums ${
                          requestedPlayers === n
                            ? 'bg-[#EED27E] text-[#1A1306]'
                            : 'bg-white/10 text-slate-200 hover:bg-white/15'
                        }`}
                      >
                        {n}P
                      </button>
                    ))}
                  </div>
                </div>
              )}

              <div className="px-3 py-1.5 border-b border-white/10">
                <div className="text-[10px] font-bold uppercase tracking-wider text-white/50 mb-1.5">
                  Layout
                </div>
                <div className="flex gap-1">
                  <button
                    type="button"
                    disabled={landscapeOnly}
                    onClick={() => {
                      setOrientation('portrait');
                      setTableMenuOpen(false);
                    }}
                    className={`flex-1 px-2 py-1 text-[11px] font-medium rounded-md inline-flex items-center justify-center gap-1 ${
                      isPortraitPreview
                        ? 'bg-[#EED27E] text-[#1A1306]'
                        : landscapeOnly
                          ? 'bg-white/5 text-slate-500 cursor-not-allowed'
                          : 'bg-white/10 text-slate-200 cursor-pointer hover:bg-white/15'
                    }`}
                  >
                    <Smartphone className="w-3 h-3" />
                    Portrait
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setOrientation('landscape');
                      setTableMenuOpen(false);
                    }}
                    className={`flex-1 px-2 py-1 text-[11px] font-medium rounded-md inline-flex items-center justify-center gap-1 cursor-pointer ${
                      !isPortraitPreview
                        ? 'bg-[#EED27E] text-[#1A1306]'
                        : 'bg-white/10 text-slate-200 hover:bg-white/15'
                    }`}
                  >
                    {landscapeOnly ? <Lock className="w-3 h-3" /> : <Monitor className="w-3 h-3" />}
                    {landscapeOnly ? 'Landscape' : 'Wide'}
                  </button>
                </div>
              </div>

              <button
                type="button"
                onClick={() =>
                  onUpdateCustomization({
                    ...customization,
                    soundEnabled: !customization.soundEnabled,
                  })
                }
                className="w-full px-3 py-2 flex items-center gap-2 text-left text-slate-100 hover:bg-white/5 cursor-pointer"
              >
                {customization.soundEnabled ? (
                  <Volume2 className="w-3.5 h-3.5 text-[#EED27E]" />
                ) : (
                  <VolumeX className="w-3.5 h-3.5 text-white/45" />
                )}
                <span>{customization.soundEnabled ? 'Sound: On' : 'Sound: Off'}</span>
              </button>

              {(isTrickTakingMode(gameMode) ||
                isGujaratTrickMode(gameMode) ||
                isIndianRegionalMode(gameMode) ||
                gameMode === 'crazy8s') && (
                <button
                  type="button"
                  onClick={() => {
                    setSelectedCardId(null);
                    setEasyConfirmMode((m) => (m === 'one_tap' ? 'confirm' : 'one_tap'));
                    setTableMenuOpen(false);
                  }}
                  className="w-full px-3 py-2 flex items-center gap-2 text-left text-slate-100 hover:bg-white/5 cursor-pointer"
                >
                  <Hand className="w-3.5 h-3.5 text-[#EED27E]" />
                  <span>Play Mode: {easyConfirmMode === 'one_tap' ? '1-Tap' : '2-Tap Easy'}</span>
                </button>
              )}

              <button
                type="button"
                onClick={() => {
                  setRulesOpen(true);
                  setTableMenuOpen(false);
                }}
                className="w-full px-3 py-2 flex items-center gap-2 text-left text-slate-100 hover:bg-white/5 cursor-pointer"
              >
                <BookOpen className="w-3.5 h-3.5 text-[#EED27E]" />
                <span>Rules</span>
              </button>

              <button
                type="button"
                onClick={() => {
                  setChatOpen((v) => !v);
                  setTableMenuOpen(false);
                }}
                className="w-full px-3 py-2 flex items-center gap-2 text-left text-slate-100 hover:bg-white/5 cursor-pointer"
              >
                <MessageSquare className="w-3.5 h-3.5 text-[#EED27E]" />
                <span>Chat ({messages.length})</span>
              </button>

              {isMultiplayerGame(gameMode) && (
                <button
                  type="button"
                  onClick={() => {
                    onOpenWifiModal('host');
                    setTableMenuOpen(false);
                  }}
                  className="w-full px-3 py-2 flex items-center gap-2 text-left text-[#F3D785] font-semibold hover:bg-white/5 cursor-pointer"
                >
                  <Wifi className="w-3.5 h-3.5 text-[#EED27E]" />
                  <span>{wifiRoom ? `Wi-Fi: ${wifiRoom.code}` : 'Host / Join Wi-Fi'}</span>
                </button>
              )}

              {gameMode !== 'solitaire' && (
                <button
                  type="button"
                  onClick={() => {
                    dealNewMatch();
                    setTableMenuOpen(false);
                  }}
                  className="w-full px-3 py-2 flex items-center gap-2 text-left text-slate-100 hover:bg-white/5 cursor-pointer border-t border-white/10"
                >
                  <RotateCcw className="w-3.5 h-3.5 text-[#EED27E]" />
                  <span>New Deal</span>
                </button>
              )}

              <button
                type="button"
                onClick={() => {
                  setTableMenuOpen(false);
                  onReturnLobby();
                }}
                className="w-full px-3 py-2 flex items-center gap-2 text-left text-rose-300 font-semibold hover:bg-white/5 cursor-pointer"
              >
                <ArrowLeft className="w-3.5 h-3.5" />
                <span>Exit to Lobby</span>
              </button>
            </div>
          )}
        </div>
      </div>

      {/* Main Parlor Card Desk + Felt Arena + Optional Chat Drawer */}
      <div
        className={`room-theme-${customization.roomTheme ?? 'mahogany_parlor'} room-ambient-backdrop rounded-[38px] p-2 sm:p-3 flex flex-col lg:flex-row gap-6 items-start justify-center`}
      >
        <div
          className={`wood-desk-frame p-2.5 sm:p-4 rounded-[32px] transition-all duration-200 relative ${
            isPortraitPreview ? 'w-full max-w-[446px] mx-auto' : 'w-full flex-1'
          }`}
        >
          {/* Theme-matched metal corner stud accents */}
          <span aria-hidden="true" className="pointer-events-none absolute top-3 left-3 w-2.5 h-2.5 rounded-full shadow-xs" style={{background: 'radial-gradient(circle at 30% 30%, #fffdf5, var(--room-metal) 45%, var(--room-metal-dark) 100%)'}} />
          <span aria-hidden="true" className="pointer-events-none absolute top-3 right-3 w-2.5 h-2.5 rounded-full shadow-xs" style={{background: 'radial-gradient(circle at 30% 30%, #fffdf5, var(--room-metal) 45%, var(--room-metal-dark) 100%)'}} />
          <span aria-hidden="true" className="pointer-events-none absolute bottom-3 left-3 w-2.5 h-2.5 rounded-full shadow-xs" style={{background: 'radial-gradient(circle at 30% 30%, #fffdf5, var(--room-metal) 45%, var(--room-metal-dark) 100%)'}} />
          <span aria-hidden="true" className="pointer-events-none absolute bottom-3 right-3 w-2.5 h-2.5 rounded-full shadow-xs" style={{background: 'radial-gradient(circle at 30% 30%, #fffdf5, var(--room-metal) 45%, var(--room-metal-dark) 100%)'}} />
          <span
            aria-hidden="true"
            className="pointer-events-none absolute top-2 left-1/2 -translate-x-1/2 w-24 h-0.5 rounded-full"
            style={{background: 'linear-gradient(90deg, transparent, var(--room-metal), transparent)', opacity: 0.65}}
          />
          <div
            onPointerDownCapture={handlePlayerPointerCapture}
            className={`${feltBg} felt-glow-surface wood-desk-inlay text-white rounded-[22px] flex flex-col justify-between relative overflow-hidden ${
              isPortraitPreview ? 'min-h-[660px] p-4' : 'min-h-[560px] p-5 sm:p-7'
            }`}
          >
          {/* Inner Oval Casino Racetrack Pinstripe */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-4 sm:inset-7 oval-felt-racetrack"
          />
          <ClubRegaleFeltWatermark compact={isPortraitPreview} />

          {/* Orientation & Seat-Aware Perimeter Rivals Rim (West / North Arc / East) */}
          {(() => {
            const rivalTurnSeat = isTrickTakingMode(gameMode)
              ? trickTurn > 0
                ? trickTurn
                : 1
              : gameMode === 'crazy8s' && switchTurn > 0
                ? switchTurn
                : 1;
            const rivalSpeaking = !isPlayerTurn && !gameOverInfo && effectivePlayers > 1;
            if (effectivePlayers <= 1) return null;

            const useWestEastRails = !isPortraitPreview && tableOpponents.length >= 3;
            const leftRailOpp = useWestEastRails ? tableOpponents[0] : null;
            const rightRailOpp = useWestEastRails ? tableOpponents[tableOpponents.length - 1] : null;
            const topRimOpps = useWestEastRails ? tableOpponents.slice(1, -1) : tableOpponents;

            const renderRivalToken = (opp: (typeof tableOpponents)[number], compactSize: 'sm' | 'md') => {
              const isTurnSeat = opp.seatIndex === rivalTurnSeat;
              const seatEvent = rivalSeatReactions[opp.seatIndex];
              const resolvedRivalMood: ToonMood =
                seatEvent?.mood ??
                (opp.isHumanWifi && opp.remoteMood
                  ? opp.remoteMood
                  : rivalSpeaking && isTurnSeat
                    ? 'think'
                    : 'idle');
              const bubbleText =
                seatEvent?.line ??
                (rivalSpeaking && isTurnSeat ? opp.banter[0] : null);
              const rivalCardCount = isTrickTakingMode(gameMode)
                ? (trickHands[opp.seatIndex]?.length ?? 0)
                : gameMode === 'crazy8s'
                  ? (switchHands[opp.seatIndex]?.length ?? 0)
                  : 3;

              return opp.avatarId === 'card_kid' || opp.avatarId === 'fouji' || opp.avatarId === 'kano' || opp.avatarId === 'vm' || opp.avatarId === 'munnabhai' || opp.avatarId === 'jesal' ? (
                <AnimatedToonCharacter
                  characterId={opp.avatarId}
                  mood={resolvedRivalMood}
                  size={compactSize}
                  nameplate={opp.name}
                  activeTurn={rivalSpeaking && isTurnSeat}
                  speechBubble={bubbleText}
                />
              ) : (
                <OpponentStandee
                  opponent={{...opp, id: opp.avatarId}}
                  mood={resolvedRivalMood}
                  size={compactSize}
                  isActiveTurn={rivalSpeaking && isTurnSeat}
                  speechBubble={bubbleText}
                  miniCardCount={rivalCardCount}
                  index={opp.seatIndex}
                />
              );
            };

            return (
              <div className="relative z-10 mb-3 pt-2 pb-2 flex items-center justify-between gap-2 sm:gap-4 border-b border-[#EED27E]/15">
                {leftRailOpp && (
                  <div className="hidden sm:flex flex-col items-center shrink-0 pl-1">
                    {renderRivalToken(leftRailOpp, 'sm')}
                  </div>
                )}
                <div className="flex-1 flex flex-wrap items-end justify-center gap-3 sm:gap-6">
                  {topRimOpps.map((opp, idx) => {
                    const showArcLift = !isPortraitPreview && topRimOpps.length >= 3 && idx > 0 && idx < topRimOpps.length - 1;
                    return (
                      <div
                        key={`${opp.avatarId}-${opp.seatIndex}`}
                        className={`flex flex-col items-center transition-transform ${showArcLift ? '-mt-2' : ''}`}
                      >
                        {renderRivalToken(opp, effectivePlayers >= 5 || isPortraitPreview ? 'sm' : 'md')}
                      </div>
                    );
                  })}
                </div>
                {rightRailOpp && (
                  <div className="hidden sm:flex flex-col items-center shrink-0 pr-1">
                    {renderRivalToken(rightRailOpp, 'sm')}
                  </div>
                )}
              </div>
            );
          })()}

          {gameMode === 'solitaire' ? (
            <SolitaireBoard
              customization={customization}
              onWin={() => handleBoardMatchComplete(true, 'solitaire')}
              onCharacterReact={handleCharacterReact}
              onReturnLobby={onReturnLobby}
            />
          ) : isGujaratTrickMode(gameMode) ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <GujaratTricksBoard
                gameMode={gameMode}
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                customization={customization}
                easyConfirmMode={easyConfirmMode}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={(won, mode) => handleBoardMatchComplete(won, mode)}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : isGujaratPartyMode(gameMode) ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <GujaratPartyBoard
                gameMode={gameMode}
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                chips={profile.chips}
                customization={customization}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={handleBoardMatchComplete}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : isIndianRegionalMode(gameMode) ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <IndianRegionalBoard
                gameMode={gameMode}
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                chips={profile.chips}
                customization={customization}
                easyConfirmMode={easyConfirmMode}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={handleBoardMatchComplete}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : isSoloCasinoMode(gameMode) ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <SoloCasinoBoard
                gameMode={gameMode}
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                chips={profile.chips}
                customization={customization}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={handleBoardMatchComplete}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : isClassicArcadeMode(gameMode) ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <ClassicArcadeBoard
                gameMode={gameMode}
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                customization={customization}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={(won, mode) => handleBoardMatchComplete(won, mode)}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : isUnoFamilyMode(gameMode) ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <UnoFamilyBoard
                gameMode={gameMode}
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                customization={customization}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={handleBoardMatchComplete}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : isExtendedSoloPartyMode(gameMode) ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <ExtendedSoloPartyBoard
                gameMode={gameMode}
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                chips={profile.chips}
                customization={customization}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={handleBoardMatchComplete}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : isNewIndianTrickMode(gameMode) ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <NewIndianAndTrickBoard
                gameMode={gameMode}
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                chips={profile.chips}
                customization={customization}
                easyConfirmMode={easyConfirmMode}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={handleBoardMatchComplete}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : isNewSheddingRummyMode(gameMode) ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <NewSheddingAndRummyBoard
                gameMode={gameMode}
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                customization={customization}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={handleBoardMatchComplete}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : gameMode === 'thoso' ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <ThosoBoard
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                customization={customization}
                easyConfirmMode={easyConfirmMode}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={handleBoardMatchComplete}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : gameMode === 'chataigrid' ? (
            <>
              {heldRuleNote && (
                <div className="mb-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}
              <ChataiGridBoard
                difficulty={difficulty}
                playerName={profile.name}
                seatLabels={seatLabels}
                customization={customization}
                resetSignal={gujaratResetSignal}
                onHoldRule={setHeldRuleNote}
                onMatchComplete={handleBoardMatchComplete}
                onCharacterReact={handleCharacterReact}
                onReturnLobby={onReturnLobby}
              />
            </>
          ) : (
            <>
              {/* HUD Header */}
              <div className="flex flex-wrap items-center justify-between gap-3 pb-3 border-b border-white/10 text-xs">
                <div className="font-medium text-white/90">
                  {isTrickTakingMode(gameMode)
                    ? trickBanner
                    : gameMode === 'crazy8s'
                      ? switchBanner
                      : bjBanner}
                </div>
                {isTrickTakingMode(gameMode) && (
                  <div className="tabular-nums text-[#F3D785] font-semibold">
                    {gameMode === 'hearts'
                      ? `Penalty Points: ${heartsPoints[0]}`
                      : `Trump: ${SUIT_LABEL[trumpSuit]} (${SUIT_SYMBOL[trumpSuit]}) · Tricks ${tricksWon[0]}`}
                  </div>
                )}
                {gameMode === 'crazy8s' && (
                  <div className="tabular-nums text-[#F3D785] font-semibold">
                    Active Suit: {SUIT_LABEL[switchActiveSuit]} ({SUIT_SYMBOL[switchActiveSuit]}) ·
                    Stock {switchDeck.length}
                  </div>
                )}
                {gameMode === 'blackjack' && (
                  <div className="tabular-nums text-[#F3D785] font-semibold">
                    Chips: {profile.chips} · Bet: {bjBet}
                  </div>
                )}
              </div>

              {heldRuleNote && (
                <div className="mt-3 px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F7E5A8] flex items-center justify-between gap-3">
                  <span>{heldRuleNote}</span>
                  <button
                    type="button"
                    onClick={() => setHeldRuleNote(null)}
                    aria-label="Dismiss card rule hint"
                    className="text-white/70 hover:text-white cursor-pointer shrink-0"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}

              {isTrickTakingMode(gameMode) && (
                <>
                  {/* Compact Seat Count & Tricks Tally Bar */}
                  <div className="py-2 grid grid-cols-3 gap-2 text-center text-xs relative z-10">
                    {[1, 2, 3].map((seat) => {
                      const activeSeat = trickTurn === seat;
                      return (
                        <div
                          key={seat}
                          className={`rounded-lg px-2.5 py-1.5 border flex items-center justify-between gap-2 ${
                            activeSeat
                              ? 'bg-[#EED27E]/15 border-[#EED27E]'
                              : 'bg-black/25 border-white/10'
                          }`}
                        >
                          <span className="font-semibold truncate">{seatLabels[seat]}</span>
                          <span className="text-white/80 tabular-nums shrink-0">
                            {trickHands[seat]?.length ?? 0}c ·{' '}
                            {gameMode === 'hearts'
                              ? `${heartsPoints[seat]} pts`
                              : `${tricksWon[seat]} won`}
                          </span>
                        </div>
                      );
                    })}
                  </div>

                  {/* Compass-Aligned Center Trick Drop Zone */}
                  <div
                    className={`relative z-10 my-3 py-6 px-4 rounded-2xl border transition-colors flex flex-col items-center justify-center min-h-[185px] ${
                      isSlidingToPlay
                        ? 'bg-[#EED27E]/15 border-[#EED27E]'
                        : 'bg-black/20 border-[#EED27E]/20'
                    }`}
                  >
                    {isSlidingToPlay && (
                      <p className="text-xs font-semibold text-[#F3D785] mb-2">
                        Release card above to play
                      </p>
                    )}
                    {currentTrick.length === 0 ? (
                      <p className="text-xs text-white/65 text-center">
                        {trickTurn === 0
                          ? 'Tap or slide a highlighted card upward to play · Hold any card to inspect rules.'
                          : `Waiting for ${seatLabels[trickTurn]} to lead...`}
                      </p>
                    ) : (
                      (() => {
                        const trickCompleted = currentTrick.length === 4;
                        const effectiveTrumpForPreview =
                          gameMode === 'hearts' ? currentTrick[0].card.suit : trumpSuit;
                        const previewWinnerSeat = trickCompleted
                          ? (getCurrentTrickWinner(currentTrick, effectiveTrumpForPreview)?.seatIndex ?? 0)
                          : null;
                        return (
                          <div className="flex flex-col items-center gap-2 w-full">
                            {previewWinnerSeat !== null && (
                              <span className="text-[11px] font-bold text-[#F3D785]">
                                {seatLabels[previewWinnerSeat]} takes the trick
                              </span>
                            )}
                            <div className="flex flex-wrap items-center justify-center gap-3 sm:gap-5 py-2">
                              {currentTrick.map((play, idx) => {
                                const isLatest = idx === currentTrick.length - 1;
                                const isWinner = previewWinnerSeat === play.seatIndex;
                                const compassMotion =
                                  play.seatIndex === 0
                                    ? 'translate-y-2.5 -rotate-2'
                                    : play.seatIndex === 1
                                      ? '-translate-x-1.5 -rotate-6'
                                      : play.seatIndex === 2
                                        ? '-translate-y-2.5 rotate-2'
                                        : 'translate-x-1.5 rotate-6';
                                return (
                                  <div
                                    key={play.card.id}
                                    className={`flex flex-col items-center gap-1.5 transition-transform ${compassMotion}`}
                                  >
                                    <PlayingCard
                                      card={play.card}
                                      cardBack={customization.cardBack}
                                      cardFace={customization.cardFace}
                                      largeIndex={customization.largeIndex}
                                      roundedCorners={customization.roundedCorners}
                                      size="md"
                                      entryDirection={getSeatEntryDirection(play.seatIndex, 4)}
                                      isLatestPlay={trickCompleted ? isWinner : isLatest}
                                    />
                                    <span
                                      className={`text-[11px] font-semibold ${
                                        isWinner || (!trickCompleted && isLatest)
                                          ? 'text-[#F3D785]'
                                          : 'text-white/85'
                                      }`}
                                    >
                                      {seatLabels[play.seatIndex]}
                                      {isWinner ? ' · Wins' : !trickCompleted && isLatest ? ' · Latest' : ''}
                                    </span>
                                  </div>
                                );
                              })}
                            </div>
                          </div>
                        );
                      })()
                    )}
                  </div>

                  <div className="relative z-10 pt-3 border-t border-white/10 space-y-2.5">
                    <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                      <span className="font-semibold">
                        {profile.name}
                        {trickTurn === 0 ? ' · Your Turn' : ''}
                      </span>
                      <div className="flex flex-wrap items-center gap-3">
                        <ArrangeHandBar
                          styles={['color', 'rank']}
                          activeStyle={arrangeStyle}
                          onArrange={(style) => {
                            setArrangeStyle(style);
                            setTrickHands((prev) =>
                              prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                            );
                            playCardSnap(customization.soundEnabled);
                            triggerHaptic('tap', customization.hapticsEnabled);
                          }}
                        />
                        <span className="text-white/75 tabular-nums">
                          {trickHands[0]?.length ?? 0} cards
                        </span>
                      </div>
                    </div>
                    <div className="flex items-center -space-x-2 sm:-space-x-1.5 overflow-x-auto pb-2 pt-3 px-2">
                      {(trickHands[0] ?? []).map((card, idx) => {
                        const isTurn = trickTurn === 0 && currentTrick.length < 4 && !gameOverInfo;
                        const isLegal = legalTrickSet.has(card.id);
                        return (
                          <PlayingCard
                            key={card.id}
                            card={card}
                            cardBack={customization.cardBack}
                            cardFace={customization.cardFace}
                            largeIndex={customization.largeIndex}
                            roundedCorners={customization.roundedCorners}
                            playable={isTurn && isLegal}
                            dimmed={isTurn && !isLegal}
                            selected={selectedCardId === card.id}
                            dealIndex={idx}
                            onDragStateChange={setIsSlidingToPlay}
                            onClick={() => handleEasyCardTap(card, isTurn, isLegal, handlePlayTrickCard)}
                            onSwipeUp={() => {
                              setHeldRuleNote(null);
                              setSelectedCardId(null);
                              handlePlayTrickCard(card);
                            }}
                            onLongPress={() => {
                              triggerHaptic('tap', customization.hapticsEnabled);
                              setHeldRuleNote(
                                describeCardInGame(
                                  card,
                                  gameMode,
                                  trumpSuit,
                                  currentTrick[0]?.card.suit ?? trumpSuit,
                                  isLegal,
                                ),
                              );
                            }}
                          />
                        );
                      })}
                    </div>
                  </div>
                </>
              )}

              {gameMode === 'crazy8s' && (
                <>
                  <div className="py-2 flex flex-wrap items-center justify-center gap-2 text-xs relative z-10">
                    {seatLabels.slice(1).map((name, idx) => {
                      const seat = idx + 1;
                      const activeSeat = switchTurn === seat;
                      return (
                        <div
                          key={`${name}-${seat}`}
                          className={`px-3 py-1.5 rounded-lg border flex items-center gap-2 ${
                            activeSeat
                              ? 'bg-[#EED27E]/15 border-[#EED27E]'
                              : 'bg-black/25 border-white/10'
                          }`}
                        >
                          <span className="font-semibold">{name}</span>
                          <span className="text-white/75 tabular-nums">
                            {switchHands[seat]?.length ?? 0} cards
                          </span>
                        </div>
                      );
                    })}
                  </div>

                  <div
                    className={`my-4 py-6 rounded-2xl border transition-colors flex flex-col items-center justify-center gap-4 ${
                      isSlidingToPlay
                        ? 'bg-[#EED27E]/15 border-[#EED27E]'
                        : 'bg-black/25 border-white/10'
                    }`}
                  >
                    {isSlidingToPlay && (
                      <p className="text-xs font-semibold text-[#F3D785]">
                        Release card above to discard
                      </p>
                    )}
                    <div className="flex items-center justify-center gap-6 sm:gap-10">
                      <div className="flex flex-col items-center gap-2">
                        <PlayingCard
                          faceDown
                          cardBack={customization.cardBack}
                          roundedCorners={customization.roundedCorners}
                          size="md"
                          onClick={switchTurn === 0 ? handleSwitchDraw : undefined}
                          onSwipeUp={switchTurn === 0 ? handleSwitchDraw : undefined}
                          onLongPress={() => {
                            triggerHaptic('tap', customization.hapticsEnabled);
                            setHeldRuleNote(
                              'Stock Deck · Tap or slide upward to draw 1 card if you cannot match.',
                            );
                          }}
                        />
                        <button
                          type="button"
                          disabled={switchTurn !== 0}
                          onClick={handleSwitchDraw}
                          className="text-xs font-medium text-white/90 hover:text-white disabled:opacity-50 cursor-pointer"
                        >
                          Draw Card ({switchDeck.length})
                        </button>
                      </div>

                      {switchDiscard.length > 0 && (() => {
                        const topCard = switchDiscard[switchDiscard.length - 1];
                        const switchCount = Math.max(2, switchHands.length);
                        const activeSwitchCard = switchLastPlay?.cardId === topCard.id ? switchLastPlay : null;
                        return (
                          <div className="flex flex-col items-center gap-1.5">
                            <PlayingCard
                              key={topCard.id}
                              card={topCard}
                              cardFace={customization.cardFace}
                              largeIndex={customization.largeIndex}
                              roundedCorners={customization.roundedCorners}
                              size="md"
                              entryDirection={
                                activeSwitchCard
                                  ? getSeatEntryDirection(activeSwitchCard.seat, switchCount)
                                  : 'deck'
                              }
                              isLatestPlay={Boolean(activeSwitchCard)}
                              onLongPress={() => {
                                triggerHaptic('tap', customization.hapticsEnabled);
                                setHeldRuleNote(
                                  describeCardInGame(
                                    topCard,
                                    'crazy8s',
                                    trumpSuit,
                                    switchActiveSuit,
                                    true,
                                  ),
                                );
                              }}
                            />
                            <span className="text-xs text-white/80">
                              Suit: {SUIT_LABEL[switchActiveSuit]} {SUIT_SYMBOL[switchActiveSuit]}
                            </span>
                            {activeSwitchCard && (
                              <span className="text-[11px] font-semibold text-[#F3D785]">
                                {activeSwitchCard.label}
                              </span>
                            )}
                          </div>
                        );
                      })()}
                    </div>
                  </div>

                  {pendingWildCard && (
                    <div className="mb-3 p-3 rounded-xl bg-black/50 border border-[#EED27E]/50 flex flex-wrap items-center justify-between gap-3">
                      <span className="text-xs font-medium">Choose suit for Wild 8:</span>
                      <div className="flex items-center gap-2">
                        {SUITS.map((s) => (
                          <button
                            key={s}
                            type="button"
                            onClick={() => {
                              const card = pendingWildCard;
                              setPendingWildCard(null);
                              executeSwitchCard(card, s);
                            }}
                            className="px-3 py-1.5 text-xs font-semibold bg-[#EED27E] text-[#1A1306] rounded-lg cursor-pointer"
                          >
                            {SUIT_SYMBOL[s]} {SUIT_LABEL[s]}
                          </button>
                        ))}
                      </div>
                    </div>
                  )}

                  <div className="pt-3 border-t border-white/10 space-y-2.5">
                    <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                      <span className="font-semibold">
                        {profile.name}
                        {switchTurn === 0
                          ? ' · Your Turn'
                          : ` · Waiting for ${seatLabels[switchTurn]}`}
                      </span>
                      <div className="flex flex-wrap items-center gap-3">
                        <ArrangeHandBar
                          styles={['color', 'sets', 'rank']}
                          activeStyle={arrangeStyle}
                          onArrange={(style) => {
                            setArrangeStyle(style);
                            setSwitchHands((prev) =>
                              prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                            );
                            playCardSnap(customization.soundEnabled);
                            triggerHaptic('tap', customization.hapticsEnabled);
                          }}
                        />
                        <span className="text-white/75 tabular-nums">
                          {switchHands[0]?.length ?? 0} cards
                        </span>
                      </div>
                    </div>
                    <div className="flex items-center -space-x-2 sm:-space-x-1.5 overflow-x-auto pb-2 pt-3 px-2">
                      {(switchHands[0] ?? []).map((card, idx) => {
                        const isTurn = switchTurn === 0 && !gameOverInfo && !pendingWildCard;
                        const isLegal = legalSwitchSet.has(card.id);
                        return (
                          <PlayingCard
                            key={card.id}
                            card={card}
                            cardBack={customization.cardBack}
                            cardFace={customization.cardFace}
                            largeIndex={customization.largeIndex}
                            roundedCorners={customization.roundedCorners}
                            playable={isTurn && isLegal}
                            dimmed={isTurn && !isLegal}
                            selected={selectedCardId === card.id}
                            dealIndex={idx}
                            onDragStateChange={setIsSlidingToPlay}
                            onClick={() =>
                              handleEasyCardTap(card, isTurn, isLegal, handlePlaySwitchCard)
                            }
                            onSwipeUp={() => {
                              setHeldRuleNote(null);
                              setSelectedCardId(null);
                              handlePlaySwitchCard(card);
                            }}
                            onLongPress={() => {
                              triggerHaptic('tap', customization.hapticsEnabled);
                              setHeldRuleNote(
                                describeCardInGame(
                                  card,
                                  'crazy8s',
                                  trumpSuit,
                                  switchActiveSuit,
                                  isLegal,
                                ),
                              );
                            }}
                          />
                        );
                      })}
                    </div>
                  </div>
                </>
              )}

              {gameMode === 'blackjack' && (
                <>
                  <div className="py-5 flex flex-col items-center gap-3">
                    <div className="text-xs text-white/80 font-medium tabular-nums">
                      Dealer ({defaultByteOpponent.name}) ·{' '}
                      {bjDealerRevealed
                        ? `Total ${blackjackHandValue(bjDealer).total}`
                        : 'Hole card hidden'}
                    </div>
                    <div className="flex items-center justify-center gap-4">
                      {bjPhase === 'player' && (
                        <PlayingCard
                          faceDown
                          cardBack={customization.cardBack}
                          roundedCorners={customization.roundedCorners}
                          size="lg"
                          onClick={() => handleBjHit(false)}
                          onSwipeUp={() => handleBjHit(false)}
                          onLongPress={() => {
                            triggerHaptic('tap', customization.hapticsEnabled);
                            setHeldRuleNote(
                              'Dealer Shoe · Tap or slide up on the shoe to Hit (+1 card).',
                            );
                          }}
                        />
                      )}
                      {bjDealer.map((card, idx) => (
                        <PlayingCard
                          key={card.id}
                          card={card}
                          faceDown={idx === 1 && !bjDealerRevealed}
                          cardBack={customization.cardBack}
                          cardFace={customization.cardFace}
                          largeIndex={customization.largeIndex}
                          roundedCorners={customization.roundedCorners}
                          size="lg"
                          dealIndex={idx}
                        />
                      ))}
                    </div>
                  </div>

                  <div className="py-5 flex flex-col items-center gap-4 border-t border-white/10">
                    <div className="text-xs text-white/90 font-semibold tabular-nums">
                      {profile.name} · Hand Total {blackjackHandValue(bjPlayer).total}
                    </div>
                    <div className="flex flex-wrap items-center justify-center gap-3">
                      {bjPlayer.map((card, idx) => (
                        <PlayingCard
                          key={card.id}
                          card={card}
                          cardBack={customization.cardBack}
                          cardFace={customization.cardFace}
                          largeIndex={customization.largeIndex}
                          roundedCorners={customization.roundedCorners}
                          size="lg"
                          dealIndex={idx}
                          onLongPress={() => {
                            triggerHaptic('tap', customization.hapticsEnabled);
                            setHeldRuleNote(
                              describeCardInGame(card, 'blackjack', trumpSuit, trumpSuit, true),
                            );
                          }}
                        />
                      ))}
                    </div>

                    {bjPhase === 'player' && (
                      <div className="flex flex-wrap items-center justify-center gap-3 pt-2">
                        <button
                          type="button"
                          onClick={() => handleBjHit(false)}
                          className="px-5 py-2.5 bg-white text-slate-950 text-xs font-bold rounded-xl hover:bg-emerald-50 cursor-pointer"
                        >
                          Hit
                        </button>
                        <button
                          type="button"
                          onClick={() => resolveBlackjack(bjPlayer, bjDealer, bjBet)}
                          className="px-5 py-2.5 bg-black/35 border border-white/25 text-white text-xs font-bold rounded-xl hover:bg-black/50 cursor-pointer"
                        >
                          Stand
                        </button>
                        {bjPlayer.length === 2 && (
                          <button
                            type="button"
                            onClick={() => handleBjHit(true)}
                            className="px-5 py-2.5 bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
                          >
                            Double Down ({bjBet * 2})
                          </button>
                        )}
                      </div>
                    )}
                  </div>
                </>
              )}
            </>
          )}

          {/* Compact Bottom-Left Player Corner Medallion (Non-Intrusive, Zero Hand Crowding) */}
          <div className="relative z-10 mt-3 pt-3 border-t border-[#EED27E]/20 flex flex-wrap items-end justify-between gap-3">
            <div className="flex items-end gap-2.5">
              <AnimatedToonCharacter
                characterId={profile.selectedCharacter}
                mood={effectivePlayerMood}
                size="sm"
                nameplate={profile.name}
                activeTurn={isPlayerTurn}
                speechBubble={emoteBubble}
              />
              <div className="space-y-0.5 pb-1">
                <div className="text-xs font-semibold text-white">
                  {CHARACTER_ROSTER.find((c) => c.id === profile.selectedCharacter)?.name ?? 'JJ'} ·{' '}
                  {TOON_MOOD_META[effectivePlayerMood].label}
                </div>
                <div className="flex items-center gap-2 text-[11px] text-emerald-100/70">
                  <span>{isPlayerTurn ? 'Your turn' : 'Table active'}</span>
                  {effectiveTurnTimerOn && isPlayerTurn && !gameOverInfo && (
                    <span
                      className={`font-bold tabular-nums px-1.5 py-0.5 rounded-md border ${
                        turnTimeLeft <= 5
                          ? 'border-rose-400/70 bg-rose-950/70 text-rose-200 animate-pulse'
                          : 'border-[#EED27E]/60 bg-[#0F3325] text-[#F3D785]'
                      }`}
                    >
                      {turnTimeLeft}s
                    </span>
                  )}
                </div>
              </div>
            </div>

            <div className="text-right text-xs text-emerald-100/75 pb-1">
              <div className="font-semibold text-[#F3D785]">
                {getOrientationTag(gameMode, requestedPlayers)}
              </div>
              <div className="mt-0.5 tabular-nums">
                {effectivePlayers === 1
                  ? 'Solo Seat'
                  : `${effectivePlayers} Seats · ${isPlayerTurn ? 'Your Move' : 'Table Acting'}`}
              </div>
            </div>
          </div>

          {rulesOpen && (
            <div className="absolute inset-0 bg-black/75 backdrop-blur-[2px] flex items-center justify-center p-4 sm:p-6 z-30">
              <div className="bg-[#0D2E23] border border-[#EED27E]/60 text-white rounded-2xl p-5 sm:p-6 max-w-md w-full space-y-4 shadow-2xl max-h-[90%] overflow-y-auto">
                <div className="flex items-start justify-between gap-3 border-b border-white/10 pb-3">
                  <div>
                    <p className="text-xs font-semibold text-[#EED27E]">Rules & Touch Controls</p>
                    <h3 className="font-display text-lg font-bold">
                      {GAME_RULES_MAP[gameMode].title}
                    </h3>
                  </div>
                  <button
                    type="button"
                    onClick={() => setRulesOpen(false)}
                    aria-label="Close rules"
                    className="p-1 text-slate-300 hover:text-white cursor-pointer"
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>

                <div className="space-y-1.5">
                  <div className="text-xs font-semibold text-[#F3D785]">Objective</div>
                  <p className="text-xs text-emerald-50/90 leading-relaxed">
                    {GAME_RULES_MAP[gameMode].goal}
                  </p>
                  {GAME_RULES_MAP[gameMode].origin && (
                    <p className="text-[11px] text-emerald-100/85">
                      <span className="font-semibold text-[#F3D785]">Origin / From: </span>
                      {GAME_RULES_MAP[gameMode].origin}
                    </p>
                  )}
                </div>

                {(GAME_RULES_MAP[gameMode].setupNote || GAME_RULES_MAP[gameMode].scoringNote) && (
                  <div className="space-y-1 text-xs bg-black/25 border border-white/10 rounded-xl p-3">
                    {GAME_RULES_MAP[gameMode].setupNote && (
                      <p className="text-emerald-100/85">
                        <span className="font-semibold text-white">Deck & Deal: </span>
                        {GAME_RULES_MAP[gameMode].setupNote}
                      </p>
                    )}
                    {GAME_RULES_MAP[gameMode].scoringNote && (
                      <p className="text-emerald-100/85">
                        <span className="font-semibold text-white">Scoring: </span>
                        {GAME_RULES_MAP[gameMode].scoringNote}
                      </p>
                    )}
                  </div>
                )}

                <div className="space-y-1.5">
                  <div className="text-xs font-semibold text-[#F3D785]">Core Rules</div>
                  <ul className="space-y-1.5 text-xs text-emerald-100/85">
                    {GAME_RULES_MAP[gameMode].rules.map((rule, idx) => (
                      <li key={idx} className="flex items-start gap-2">
                        <span className="font-bold text-[#EED27E] tabular-nums">{idx + 1}.</span>
                        <span>{rule}</span>
                      </li>
                    ))}
                  </ul>
                </div>

                <div className="space-y-2 pt-1 border-t border-white/10">
                  <div className="text-xs font-semibold text-[#F3D785]">Easy Touch Handling</div>
                  <div className="grid gap-2 text-xs">
                    <div className="bg-black/30 border border-white/10 rounded-xl p-2.5">
                      <span className="font-semibold text-white">Touch (Tap): </span>
                      <span className="text-emerald-100/85">
                        {GAME_RULES_MAP[gameMode].gestures.tap}
                      </span>
                    </div>
                    <div className="bg-black/30 border border-white/10 rounded-xl p-2.5">
                      <span className="font-semibold text-white">Slide Up: </span>
                      <span className="text-emerald-100/85">
                        {GAME_RULES_MAP[gameMode].gestures.slide}
                      </span>
                    </div>
                    <div className="bg-black/30 border border-white/10 rounded-xl p-2.5">
                      <span className="font-semibold text-white">Touch & Hold: </span>
                      <span className="text-emerald-100/85">
                        {GAME_RULES_MAP[gameMode].gestures.hold}
                      </span>
                    </div>
                  </div>
                </div>

                <button
                  type="button"
                  onClick={() => setRulesOpen(false)}
                  className="w-full py-2.5 bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
                >
                  Back to Table
                </button>
              </div>
            </div>
          )}

          {gameOverInfo && (
            <div className="absolute inset-0 bg-black/70 backdrop-blur-[2px] flex items-center justify-center p-6 z-20">
              <div className="bg-[#0D2E23] border border-[#EED27E]/60 text-white rounded-2xl p-6 sm:p-8 max-w-sm w-full text-center space-y-4 shadow-2xl">
                <div className="pt-5 flex justify-center">
                  <AnimatedToonCharacter
                    characterId={profile.selectedCharacter}
                    mood={gameOverInfo.won ? 'happy' : 'shock'}
                    size="lg"
                    nameplate={profile.name}
                    speechBubble={getCharacterLine(
                      profile.selectedCharacter,
                      gameOverInfo.won ? 'victory' : 'defeat',
                    )}
                  />
                </div>
                <p className="text-xs font-semibold text-[#EED27E]">
                  {gameOverInfo.won ? 'Match Victory' : 'Round Summary'}
                </p>
                <h3 className="font-display text-2xl font-bold">{gameOverInfo.headline}</h3>
                <p className="text-sm text-emerald-100/80">{gameOverInfo.detail}</p>
                <div className="pt-2 flex items-center justify-center gap-3">
                  <button
                    type="button"
                    onClick={dealNewMatch}
                    className="px-5 py-2.5 bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-sm font-bold rounded-xl cursor-pointer whitespace-nowrap"
                  >
                    Play Again
                  </button>
                  <button
                    type="button"
                    onClick={onReturnLobby}
                    className="px-4 py-2.5 bg-white/10 hover:bg-white/15 text-white text-sm font-medium rounded-xl cursor-pointer whitespace-nowrap"
                  >
                    Lobby
                  </button>
                </div>
              </div>
            </div>
          )}
          </div>
        </div>

        {chatOpen && (
          <aside className="w-full lg:w-80 bg-[#0D2B20] border border-[#C9A44C]/35 rounded-2xl flex flex-col h-[520px] shrink-0">
            <div className="px-4 py-3 border-b border-white/10 flex items-center justify-between">
              <div>
                <h3 className="text-sm font-semibold text-white">Table Chat</h3>
                <p className="text-xs text-emerald-100/65">
                  {wifiRoom ? `Wi-Fi Room ${wifiRoom.code}` : 'Practice Table Feed'}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setChatOpen(false)}
                aria-label="Close table chat"
                className="p-1 text-slate-400 hover:text-white cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto p-4 space-y-3">
              {messages.map((m) => (
                <div key={m.id} className="space-y-0.5">
                  <div className="text-xs font-semibold text-[#EED27E]">{m.sender}</div>
                  <div className="text-sm text-slate-100 bg-black/25 border border-white/10 rounded-xl px-3 py-2">
                    {m.text}
                  </div>
                </div>
              ))}
            </div>

            <div className="px-3 pt-2 pb-1 flex flex-wrap gap-1.5 border-t border-white/10">
              {QUICK_CHAT.map((phrase) => (
                <button
                  key={phrase}
                  type="button"
                  onClick={() => sendChatMessage(phrase)}
                  className="px-2.5 py-1 text-xs bg-white/10 hover:bg-white/15 text-slate-200 rounded-md cursor-pointer"
                >
                  {phrase}
                </button>
              ))}
            </div>

            <form
              onSubmit={(e) => {
                e.preventDefault();
                sendChatMessage();
              }}
              className="p-3 flex items-center gap-2"
            >
              <input
                type="text"
                value={chatDraft}
                onChange={(e) => setChatDraft(e.target.value)}
                placeholder="Send table message..."
                className="flex-1 px-3 py-2 text-sm bg-black/30 text-white border border-white/15 rounded-xl focus:outline-none focus:ring-2 focus:ring-[#EED27E] placeholder:text-slate-400"
              />
              <button
                type="submit"
                aria-label="Send message"
                className="p-2.5 bg-[#EED27E] text-[#1A1306] rounded-xl cursor-pointer"
              >
                <Send className="w-4 h-4" />
              </button>
            </form>
          </aside>
        )}
      </div>
    </div>
  );
}
