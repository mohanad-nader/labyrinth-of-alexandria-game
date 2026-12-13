import type { CreateGameRequest, GameState } from '../models/game-state.model';

export interface StageMeta {
  mazeId: string;
  stageNumber: number;
  label: string;
}

export const CAMPAIGN_STAGES: readonly StageMeta[] = [
  { mazeId: 'tutorial', stageNumber: 0, label: 'Tutorial' },
  { mazeId: 'catacombs-1', stageNumber: 1, label: 'Stage 1' },
  { mazeId: 'catacombs-2', stageNumber: 2, label: 'Stage 2' },
  { mazeId: 'catacombs-3', stageNumber: 3, label: 'Stage 3' },
  { mazeId: 'maze-legacy', stageNumber: 4, label: 'Bonus Stage' }
];

const CLEARED_KEY = 'labyrinth_cleared_stages_v1';

export function stageOf(mazeId: string): StageMeta | undefined {
  return CAMPAIGN_STAGES.find(s => s.mazeId === mazeId);
}

export function nextStageAfter(mazeId: string): StageMeta | undefined {
  const idx = CAMPAIGN_STAGES.findIndex(s => s.mazeId === mazeId);
  return idx >= 0 && idx + 1 < CAMPAIGN_STAGES.length ? CAMPAIGN_STAGES[idx + 1] : undefined;
}

/**
 * The request that starts the next stage of an expedition. Player, difficulty, rule set and the
 * expedition seed carry over, so the whole run stays on the seed the player chose.
 */
export function nextStageRequest(finished: Pick<GameState, 'playerName' | 'level' | 'ruleSet' | 'seed'> & { hero?: { characterId?: string } },
                                 stage: StageMeta): CreateGameRequest {
  return {
    playerName: finished.playerName,
    mazeId: stage.mazeId,
    level: finished.level,
    seed: finished.seed,
    ruleSet: finished.ruleSet,
    characterId: finished.hero?.characterId
  };
}

export function getClearedStages(): Set<string> {
  try {
    const raw = localStorage.getItem(CLEARED_KEY);
    return raw ? new Set<string>(JSON.parse(raw)) : new Set<string>();
  } catch {
    return new Set<string>();
  }
}

export function markStageCleared(mazeId: string): void {
  try {
    const set = getClearedStages();
    set.add(mazeId);
    localStorage.setItem(CLEARED_KEY, JSON.stringify([...set]));
  } catch {
    // ignore storage errors in private/restricted contexts
  }
}
