import { Position } from './position.model';
import { Direction } from './enums';

export interface EffectDto {
  id: string;
  turnsLeft: number;
}

/** v2 hero status block, fed by HeroStatusEvent through HudProjector. `null` in CLASSIC. */
export interface HeroStatus {
  soul: number;
  maxSoul: number;
  riftCharges: number;
  riftMax: number;
  lampRadius: number;
  pickaxeCharges: number;
  dashCooldown: number;
  parryCooldown: number;
  specialCooldown?: number;
  characterId?: string;
  facing: Direction;
  effects: EffectDto[];
}

export interface HudData {
  lives: number;
  position: Position;
  turnNumber: number;
  compassBearing: number;
  compassDirection: string;
  gemsCollected: number;
  level: string;
  status?: HeroStatus | null;
}

export type ChronicleKind = 'info' | 'danger' | 'gem' | 'portal' | 'win' | 'depths';

export interface ChronicleEntry {
  turn: number;
  kind: ChronicleKind;
  text: string;
}
