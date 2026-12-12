import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { CreateGameRequest, GameState } from '../models/game-state.model';
import { ActionSpec, Direction } from '../models/enums';
import { HudData } from '../models/hud.model';
import { LevelSummary, MazeSummary } from '../models/maze.model';

@Injectable({ providedIn: 'root' })
export class GameApiService {
  private readonly baseUrl = '/api';

  constructor(private http: HttpClient) {}

  getMazes(): Observable<MazeSummary[]> {
    return this.http.get<MazeSummary[]>(`${this.baseUrl}/mazes`);
  }

  getLevels(): Observable<LevelSummary[]> {
    return this.http.get<LevelSummary[]>(`${this.baseUrl}/levels`);
  }

  createGame(request: CreateGameRequest): Observable<GameState> {
    return this.http.post<GameState>(`${this.baseUrl}/games`, request);
  }

  getGame(gameId: string): Observable<GameState> {
    return this.http.get<GameState>(`${this.baseUrl}/games/${gameId}`);
  }

  /** Original endpoint, unchanged (= MOVE). */
  makeMove(gameId: string, direction: Direction): Observable<GameState> {
    return this.http.post<GameState>(`${this.baseUrl}/games/${gameId}/moves`, { direction });
  }

  /** v2: MOVE / DASH / STRIKE / PARRY / FOCUS / FIRE. The server validates; an illegal action costs no turn (400). */
  act(gameId: string, spec: ActionSpec): Observable<GameState> {
    return this.http.post<GameState>(`${this.baseUrl}/games/${gameId}/actions`, spec);
  }

  getHud(gameId: string): Observable<HudData> {
    return this.http.get<HudData>(`${this.baseUrl}/games/${gameId}/hud`);
  }

  restartGame(gameId: string): Observable<GameState> {
    return this.http.post<GameState>(`${this.baseUrl}/games/${gameId}/restart`, {});
  }

  deleteGame(gameId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/games/${gameId}`);
  }
}
