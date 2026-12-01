import type {AIDifficulty, Card, Suit} from '../types/game';
import {RANK_POWER, SUITS, blackjackHandValue} from './cards';

export interface TrickPlay {
  seatIndex: number;
  card: Card;
}

export interface AIDecisionResult {
  card: Card;
  reason: string;
}

/**
 * Computes valid playable cards for Trick-Taking (Crown Whist).
 * Must follow lead suit if holding any card of that suit.
 */
export function getLegalWhistCards(hand: Card[], leadSuit: Suit | null): Card[] {
  if (!leadSuit) return hand;
  const matching = hand.filter((c) => c.suit === leadSuit);
  return matching.length > 0 ? matching : hand;
}

/**
 * Strategic yet unpredictable AI for Trick-Taking (Crown Whist).
 * Uses difficulty-calibrated lookahead + Boltzmann stochasticity so bots never play identically.
 */
export function chooseWhistBotCard(
  hand: Card[],
  currentTrick: TrickPlay[],
  trumpSuit: Suit,
  playedHistory: Card[],
  difficulty: AIDifficulty,
): AIDecisionResult {
  const leadSuit = currentTrick.length > 0 ? currentTrick[0].card.suit : null;
  const legal = getLegalWhistCards(hand, leadSuit);

  if (legal.length === 1) {
    return {card: legal[0], reason: 'Forced follow-suit play.'};
  }

  // Casual: mostly random legal moves with mild high-card bias
  if (difficulty === 'casual') {
    const idx = Math.random() < 0.72
      ? Math.floor(Math.random() * legal.length)
      : legal.length - 1;
    return {card: legal[idx], reason: 'Casual exploratory play.'};
  }

  // Determine current winning card in trick
  const trickWinner = getCurrentTrickWinner(currentTrick, trumpSuit);
  const playedIds = new Set(playedHistory.map((c) => c.id));

  const scored = legal.map((card) => {
    let score = 0;
    const isTrump = card.suit === trumpSuit;
    const power = RANK_POWER[card.rank];

    if (!leadSuit) {
      // Leading the trick
      const higherUnplayedInSuit = ['A', 'K', 'Q', 'J'].filter(
        (r) => RANK_POWER[r as Card['rank']] > power && !playedIds.has(`${card.suit}-${r}`),
      ).length;

      if (higherUnplayedInSuit === 0 && !isTrump) {
        // Boss non-trump card: strong lead
        score += 38;
      } else if (isTrump && difficulty === 'grandmaster') {
        // Occasional aggressive trump pull vs preservation
        score += Math.random() < 0.35 ? 24 : -14;
      } else {
        // Duck low in a long suit to probe voids
        score += (15 - power) * 1.4;
      }
    } else {
      // Following in trick
      const canWin = trickWinner ? beatsCard(card, trickWinner.card, leadSuit, trumpSuit) : true;
      if (canWin) {
        // Prefer winning cheaply (second/third/fourth hand economy)
        const cheapestWinBonus = 34 - power * 1.1;
        score += isTrump && card.suit !== leadSuit ? cheapestWinBonus - 8 : cheapestWinBonus;
      } else {
        // Cannot win: dump lowest non-trump card
        score += (15 - power) * 1.9 - (isTrump ? 22 : 0);
      }
    }

    // Controlled unpredictability noise: Tactical has wider noise than Grandmaster
    const noiseAmplitude = difficulty === 'tactical' ? 14 : 6.5;
    const stochasticShift = (Math.random() - 0.5) * noiseAmplitude;
    return {card, score: score + stochasticShift};
  });

  scored.sort((a, b) => b.score - a.score);

  // Grandmaster still retains a 12% mixed-strategy bluff/tempo-switch chance to pick #2
  const pickSecond =
    scored.length > 1 &&
    ((difficulty === 'tactical' && Math.random() < 0.24) ||
      (difficulty === 'grandmaster' && Math.random() < 0.12));

  const chosen = pickSecond ? scored[1].card : scored[0].card;
  const reason =
    difficulty === 'grandmaster'
      ? pickSecond
        ? 'Mixed-strategy tempo shift.'
        : 'Card-counted optimal line.'
      : 'Tactical trick evaluation.';

  return {card: chosen, reason};
}

export function beatsCard(candidate: Card, currentBest: Card, leadSuit: Suit, trumpSuit: Suit): boolean {
  const candTrump = candidate.suit === trumpSuit;
  const bestTrump = currentBest.suit === trumpSuit;
  if (candTrump && !bestTrump) return true;
  if (!candTrump && bestTrump) return false;
  if (candTrump && bestTrump) {
    return RANK_POWER[candidate.rank] > RANK_POWER[currentBest.rank];
  }
  const candFollows = candidate.suit === leadSuit;
  const bestFollows = currentBest.suit === leadSuit;
  if (candFollows && !bestFollows) return true;
  if (!candFollows && bestFollows) return false;
  return RANK_POWER[candidate.rank] > RANK_POWER[currentBest.rank];
}

export function getCurrentTrickWinner(trick: TrickPlay[], trumpSuit: Suit): TrickPlay | null {
  if (trick.length === 0) return null;
  const leadSuit = trick[0].card.suit;
  let winner = trick[0];
  for (let i = 1; i < trick.length; i++) {
    if (beatsCard(trick[i].card, winner.card, leadSuit, trumpSuit)) {
      winner = trick[i];
    }
  }
  return winner;
}

/**
 * Switch 8s (Shedding) legal card check & adaptive AI
 */
export function getLegalSwitchCards(hand: Card[], topCard: Card, activeSuit: Suit): Card[] {
  return hand.filter((c) => c.rank === '8' || c.suit === activeSuit || c.rank === topCard.rank);
}

export function chooseSwitchBotMove(
  hand: Card[],
  topCard: Card,
  activeSuit: Suit,
  nextPlayerCardCount: number,
  difficulty: AIDifficulty,
): {card: Card | null; declaredSuit: Suit; reason: string} {
  const legal = getLegalSwitchCards(hand, topCard, activeSuit);
  if (legal.length === 0) {
    return {card: null, declaredSuit: activeSuit, reason: 'No legal match — drawing from stock.'};
  }

  // Suit distribution in remaining hand
  const suitCounts: Record<Suit, number> = {spades: 0, hearts: 0, diamonds: 0, clubs: 0};
  hand.forEach((c) => {
    if (c.rank !== '8') suitCounts[c.suit] += 1;
  });

  const bestSuit = [...SUITS].sort((a, b) => suitCounts[b] - suitCounts[a])[0];

  if (difficulty === 'casual') {
    const card = legal[Math.floor(Math.random() * legal.length)];
    const randomSuit = SUITS[Math.floor(Math.random() * SUITS.length)];
    return {
      card,
      declaredSuit: card.rank === '8' ? randomSuit : card.suit,
      reason: 'Casual match play.',
    };
  }

  const scored = legal.map((card) => {
    let score = 0;
    // Shed high point cards & action cards strategically
    if (card.rank === '2' && nextPlayerCardCount <= 3) score += 40;
    if (card.rank === 'J' && nextPlayerCardCount <= 2) score += 35;
    if (card.rank === '8') {
      // Save wild 8s unless stuck or closing out
      score += legal.length === 1 ? 25 : -12;
    } else {
      score += RANK_POWER[card.rank] * 1.2;
      // Favor switching to our dominant suit
      if (card.suit === bestSuit) score += 10;
    }

    const noise = difficulty === 'tactical' ? 10 : 4.5;
    return {card, score: score + (Math.random() - 0.5) * noise};
  });

  scored.sort((a, b) => b.score - a.score);
  const chosen = scored[0].card;

  // Grandmaster occasionally bluffs wild suit if holding 2+ of secondary suit
  let declaredSuit = bestSuit;
  if (chosen.rank === '8' && difficulty === 'grandmaster' && Math.random() < 0.2) {
    const secondSuit = [...SUITS].sort((a, b) => suitCounts[b] - suitCounts[a])[1];
    declaredSuit = secondSuit || bestSuit;
  }

  return {
    card: chosen,
    declaredSuit: chosen.rank === '8' ? declaredSuit : chosen.suit,
    reason:
      chosen.rank === '8'
        ? `Played Wild 8 and pivoted suit to ${declaredSuit}.`
        : nextPlayerCardCount <= 2 && (chosen.rank === '2' || chosen.rank === 'J')
          ? 'Defensive disruption play.'
          : 'Optimal shedding line.',
  };
}

/**
 * Twenty-One Duel adaptive dealer decision
 */
export function shouldBlackjackBotHit(hand: Card[], difficulty: AIDifficulty): boolean {
  const {total, isSoft} = blackjackHandValue(hand);
  if (total < 17) return true;
  if (total === 17 && isSoft && difficulty !== 'casual') return true;
  // Unpredictable risk variance at 17 on casual
  if (difficulty === 'casual' && total === 17 && Math.random() < 0.18) return true;
  return false;
}
