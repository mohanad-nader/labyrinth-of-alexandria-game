import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';
import { ActionSpec, Direction } from '../../models/enums';
import { GameState } from '../../models/game-state.model';
import { ChronicleEntry, HudData } from '../../models/hud.model';
import { GameStateService } from '../../services/game-state.service';
import { HudService } from '../../services/hud.service';
import { MazeRenderService } from '../../services/maze-render.service';
import { SoundService } from '../../services/sound.service';
import { SpriteService } from '../../services/sprite.service';

/**
 * Controls drawer: touch controls, utilities and the chronicle. The live stats (HP, Rift Gun, gems, compass, dash, turn, time)
 * are drawn on the game screen itself by the board, from the same server-built HudData.
 */
@Component({
  selector: 'app-hud',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './hud.component.html',
  styleUrl: './hud.component.scss'
})
export class HudComponent {
  hud$: Observable<HudData | null>;
  gameState$: Observable<GameState | null>;
  chronicle$: Observable<ChronicleEntry[]>;
  statusBanner$: Observable<string>;

  constructor(
    private gameStateService: GameStateService,
    private hudService: HudService,
    private router: Router,
    public sprites: SpriteService,
    public mazeRender: MazeRenderService,
    public sound: SoundService
  ) {
    this.hud$ = this.gameStateService.hud;
    this.gameState$ = this.gameStateService.gameState;
    this.chronicle$ = this.hudService.chronicle;
    this.statusBanner$ = this.hudService.statusBanner;
  }

  move(dir: Direction): void { this.gameStateService.move(dir); }
  act(spec: ActionSpec): void { this.gameStateService.act(spec); }
  dash(facing: Direction | undefined): void { this.act({ type: 'DASH', direction: facing ?? 'RIGHT' }); }
  restart(): void { this.gameStateService.restart(); }
  backToMenu(): void { void this.router.navigate(['/']); }
}
