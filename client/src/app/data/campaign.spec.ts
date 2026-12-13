import { CAMPAIGN_STAGES, nextStageAfter, nextStageRequest } from './campaign';

describe('nextStageRequest', () => {
  const finished = { playerName: 'Nour', level: 'HARD', ruleSet: 'DEPTHS' as const, seed: 4242 };

  it('starts the next maze on the same seed, level, rule set and player', () => {
    const stage = nextStageAfter('catacombs-1')!;

    expect(nextStageRequest(finished, stage)).toEqual({
      playerName: 'Nour', mazeId: 'catacombs-2', level: 'HARD', seed: 4242, ruleSet: 'DEPTHS'
    });
  });

  it('keeps a seed of 0', () => {
    expect(nextStageRequest({ ...finished, seed: 0 }, CAMPAIGN_STAGES[1]).seed).toBe(0);
  });
});
