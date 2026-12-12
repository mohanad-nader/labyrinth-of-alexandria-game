import { Direction, GameStatus, RuleSetId } from './enums';
import { EffectDto, HudData } from './hud.model';
import { MazeDto } from './maze.model';
import { Position } from './position.model';

export interface HeroDto {
  position: Position;
  lives: number;
  maxLives: number;
  gemsCollected: number;
  // ---- v2 (all optional so a CLASSIC server still type-checks) ----
  facing?: Direction;
  soul?: number;
  maxSoul?: number;
  riftCharges?: number;
  riftMax?: number;
  lampRadius?: number;
  pickaxeCharges?: number;
  dashCooldown?: number;
  parryCooldown?: number;
  effects?: EffectDto[];
}

export interface EnemyDto {
  id: string;
  position: Position;
  staggered?: number;
}

export interface GemDto {
  position: Position;
}

export interface PickupDto {
  kind: 'PICKAXE' | 'ANKH';
  position: Position;
}

export interface HazardDto {
  kind: 'CAVE_IN';
  position: Position;
  turnsLeft: number;
}

export interface GameEventDto {
  type: string;
  timestamp: number;
  data: Record<string, any>;
}

export interface ScoreDto {
  gemsCollected: number;
  turnsTaken: number;
  livesRemaining: number;
  elapsedTimeMs: number;
}

export interface GameState {
  gameId: string;
  playerName: string;
  maze: MazeDto;
  hero: HeroDto;
  enemies: EnemyDto[];
  gems: GemDto[];
  status: GameStatus;
  turnNumber: number;
  level: string;
  seed: number;
  hud: HudData;
  events: GameEventDto[];
  score?: ScoreDto;
  // ---- v2 ----
  ruleSet?: RuleSetId;
  pickups?: PickupDto[];
  hazards?: HazardDto[];
}

export interface CreateGameRequest {
  playerName: string;
  mazeId: string;
  level: string;
  seed?: number;
  ruleSet?: RuleSetId;
}

export interface MoveRequest {
  direction: Direction;
}

export interface ErrorResponse {
  status: number;
  error: string;
  message: string;
  timestamp: string;
}
