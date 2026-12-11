import type {Card, Rank, Suit} from '../types/game';

export const SUITS: Suit[] = ['spades', 'hearts', 'clubs', 'diamonds'];
export const RANKS: Rank[] = ['2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K', 'A'];

export const SUIT_SYMBOL: Record<Suit, string> = {
  spades: '♠',
  hearts: '♥',
  diamonds: '♦',
  clubs: '♣',
};

export const SUIT_LABEL: Record<Suit, string> = {
  spades: 'Spades',
  hearts: 'Hearts',
  diamonds: 'Diamonds',
  clubs: 'Clubs',
};

export const RANK_POWER: Record<Rank, number> = {
  '2': 2,
  '3': 3,
  '4': 4,
  '5': 5,
  '6': 6,
  '7': 7,
  '8': 8,
  '9': 9,
  '10': 10,
  J: 11,
  Q: 12,
  K: 13,
  A: 14,
};

export function createStandardDeck(): Card[] {
  const deck: Card[] = [];
  for (const suit of SUITS) {
    for (const rank of RANKS) {
      deck.push({
        id: `${suit}-${rank}`,
        suit,
        rank,
      });
    }
  }
  return deck;
}

export function shuffleDeck(cards: Card[]): Card[] {
  const copy = [...cards];
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [copy[i], copy[j]] = [copy[j], copy[i]];
  }
  return copy;
}

export type CardArrangeStyle = 'color' | 'sets' | 'sequences' | 'rank';

const COLOR_SUIT_ORDER: Record<Suit, number> = {
  spades: 0,
  hearts: 1,
  clubs: 2,
  diamonds: 3,
};

const TWENTY_NINE_POWER: Record<Rank, number> = {
  J: 15,
  '9': 14,
  A: 13,
  '10': 12,
  K: 11,
  Q: 10,
  '8': 9,
  '7': 8,
  '6': 6,
  '5': 5,
  '4': 4,
  '3': 3,
  '2': 2,
};

function cardWeight(rank: Rank, highRanks29 = false): number {
  return highRanks29 ? TWENTY_NINE_POWER[rank] : RANK_POWER[rank];
}

export function sortHand(cards: Card[]): Card[] {
  return [...cards].sort((a, b) => {
    if (COLOR_SUIT_ORDER[a.suit] !== COLOR_SUIT_ORDER[b.suit]) {
      return COLOR_SUIT_ORDER[a.suit] - COLOR_SUIT_ORDER[b.suit];
    }
    return RANK_POWER[a.rank] - RANK_POWER[b.rank];
  });
}

export function sortHandByColor(cards: Card[], highRanks29 = false): Card[] {
  return [...cards].sort((a, b) => {
    if (COLOR_SUIT_ORDER[a.suit] !== COLOR_SUIT_ORDER[b.suit]) {
      return COLOR_SUIT_ORDER[a.suit] - COLOR_SUIT_ORDER[b.suit];
    }
    return cardWeight(b.rank, highRanks29) - cardWeight(a.rank, highRanks29);
  });
}

export function sortHandByRank(cards: Card[], highRanks29 = false): Card[] {
  return [...cards].sort((a, b) => {
    const diff = cardWeight(b.rank, highRanks29) - cardWeight(a.rank, highRanks29);
    if (diff !== 0) return diff;
    return COLOR_SUIT_ORDER[a.suit] - COLOR_SUIT_ORDER[b.suit];
  });
}

function extractSameSuitRuns(pool: Card[], minLen = 3): {runs: Card[][]; leftovers: Card[]} {
  const usedIds = new Set<string>();
  const runs: Card[][] = [];

  for (const suit of SUITS) {
    const suited = pool
      .filter((c) => c.suit === suit && !usedIds.has(c.id))
      .sort((a, b) => RANK_POWER[a.rank] - RANK_POWER[b.rank]);
    if (suited.length < minLen) continue;

    // Group consecutive ranks within unique rank slots, repeating if 2-deck
    const byRank = new Map<number, Card[]>();
    for (const c of suited) {
      const p = RANK_POWER[c.rank];
      const list = byRank.get(p) ?? [];
      list.push(c);
      byRank.set(p, list);
    }

    let madeProgress = true;
    while (madeProgress) {
      madeProgress = false;
      const availPowers = Array.from(byRank.entries())
        .filter(([, arr]) => arr.length > 0)
        .map(([p]) => p)
        .sort((a, b) => a - b);

      // Standard consecutive scan
      for (let i = 0; i < availPowers.length; i++) {
        const seqPowers = [availPowers[i]];
        while (
          i + 1 < availPowers.length &&
          availPowers[i + 1] === seqPowers[seqPowers.length - 1] + 1
        ) {
          i++;
          seqPowers.push(availPowers[i]);
        }
        if (seqPowers.length >= minLen) {
          const picked: Card[] = [];
          for (const p of seqPowers) {
            const c = byRank.get(p)!.shift()!;
            usedIds.add(c.id);
            picked.push(c);
          }
          runs.push(picked);
          madeProgress = true;
          break;
        }
      }

      // Check A-2-3 wrap if A(14) is still available
      if (!madeProgress && (byRank.get(14)?.length ?? 0) > 0 && (byRank.get(2)?.length ?? 0) > 0 && (byRank.get(3)?.length ?? 0) > 0) {
        const lowPowers = [14, 2, 3];
        let nextPow = 4;
        while ((byRank.get(nextPow)?.length ?? 0) > 0) {
          lowPowers.push(nextPow);
          nextPow++;
        }
        if (lowPowers.length >= minLen) {
          const picked: Card[] = [];
          for (const p of lowPowers) {
            const c = byRank.get(p)!.shift()!;
            usedIds.add(c.id);
            picked.push(c);
          }
          runs.push(picked);
          madeProgress = true;
        }
      }
    }
  }

  return {
    runs,
    leftovers: pool.filter((c) => !usedIds.has(c.id)),
  };
}

function extractRankGroups(pool: Card[], minGroupSize: number): {groups: Card[][]; leftovers: Card[]} {
  const byRank = new Map<Rank, Card[]>();
  for (const c of pool) {
    const arr = byRank.get(c.rank) ?? [];
    arr.push(c);
    byRank.set(c.rank, arr);
  }
  const groups: Card[][] = [];
  const usedIds = new Set<string>();

  const orderedRanks = Array.from(byRank.keys()).sort((a, b) => RANK_POWER[b] - RANK_POWER[a]);
  for (const r of orderedRanks) {
    const list = byRank.get(r)!;
    if (list.length >= minGroupSize) {
      const sortedGroup = [...list].sort(
        (a, b) => COLOR_SUIT_ORDER[a.suit] - COLOR_SUIT_ORDER[b.suit],
      );
      sortedGroup.forEach((c) => usedIds.add(c.id));
      groups.push(sortedGroup);
    }
  }

  return {
    groups,
    leftovers: pool.filter((c) => !usedIds.has(c.id)),
  };
}

export function sortHandBySets(cards: Card[]): Card[] {
  const {groups: bigSets, leftovers: afterBigSets} = extractRankGroups(cards, 3);
  const {runs, leftovers: afterRuns} = extractSameSuitRuns(afterBigSets, 3);
  const {groups: pairs, leftovers: rest} = extractRankGroups(afterRuns, 2);
  return [...bigSets.flat(), ...runs.flat(), ...pairs.flat(), ...sortHandByColor(rest)];
}

export function sortHandBySequences(cards: Card[]): Card[] {
  const {runs, leftovers: afterRuns} = extractSameSuitRuns(cards, 3);
  const {groups: bigSets, leftovers: afterSets} = extractRankGroups(afterRuns, 3);
  const {runs: nearRuns, leftovers: afterNear} = extractSameSuitRuns(afterSets, 2);
  const {groups: pairs, leftovers: rest} = extractRankGroups(afterNear, 2);
  return [
    ...runs.flat(),
    ...bigSets.flat(),
    ...nearRuns.flat(),
    ...pairs.flat(),
    ...sortHandByColor(rest),
  ];
}

export function arrangeHandByStyle(
  cards: Card[],
  style: CardArrangeStyle,
  highRanks29 = false,
): Card[] {
  switch (style) {
    case 'color':
      return sortHandByColor(cards, highRanks29);
    case 'sets':
      return sortHandBySets(cards);
    case 'sequences':
      return sortHandBySequences(cards);
    case 'rank':
      return sortHandByRank(cards, highRanks29);
  }
}

export function blackjackHandValue(cards: Card[]): {total: number; isSoft: boolean} {
  let total = 0;
  let aces = 0;
  for (const c of cards) {
    if (c.rank === 'A') {
      aces += 1;
      total += 11;
    } else if (['K', 'Q', 'J'].includes(c.rank)) {
      total += 10;
    } else {
      total += Number(c.rank);
    }
  }
  while (total > 21 && aces > 0) {
    total -= 10;
    aces -= 1;
  }
  return {total, isSoft: aces > 0};
}
