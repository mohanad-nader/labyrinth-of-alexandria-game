import { CellType, Theme } from './enums';

export interface MazeDto {
  id: string;
  name: string;
  width: number;
  height: number;
  cells: CellType[][];
  /** v2: presentation theme chosen by the server's ThemeRegistry. Missing on a CLASSIC-only server, defaults to CATACOMB. */
  theme?: Theme;
}

export interface MazeSummary {
  id: string;
  name: string;
  sourceFormat: string;
  width: number;
  height: number;
  theme?: Theme;
}

export interface LevelSummary {
  id: string;
  displayName: string;
  description: string;
  enemyCount: number;
}
