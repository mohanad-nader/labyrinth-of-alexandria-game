export type GameStatus = 'IN_PROGRESS' | 'WON' | 'LOST';
export type Direction = 'UP' | 'DOWN' | 'LEFT' | 'RIGHT';
export type CellType = 'WALL' | 'FLOOR' | 'ENTRANCE' | 'EXIT' | 'WELL' | 'LOOPHOLE' | 'CRACKED_WALL' | 'RUBBLE';
export type ActionType = 'MOVE' | 'DASH' | 'STRIKE' | 'PARRY' | 'FOCUS' | 'FIRE' | 'TURN' | 'SPECIAL' | 'TUTORIAL_NEXT';
export type Theme = 'CATACOMB' | 'PHARAONIC' | 'GREEK' | 'LIBRARY';
export type RuleSetId = 'CLASSIC' | 'DEPTHS';

/** What the player asked for. `direction` is only used by MOVE and DASH; the server uses hero.facing for the rest. */
export interface ActionSpec {
  type: ActionType;
  direction?: Direction;
}
