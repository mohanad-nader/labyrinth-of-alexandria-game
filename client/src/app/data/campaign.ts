export interface StageMeta {
  mazeId: string;
  stageNumber: number;
  label: string;
}

export const CAMPAIGN_STAGES: readonly StageMeta[] = [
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
