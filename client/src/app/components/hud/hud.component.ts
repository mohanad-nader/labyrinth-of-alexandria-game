import { AfterViewInit, Component, ElementRef, OnDestroy, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { Observable, Subscription } from 'rxjs';
import { ActionSpec, Direction } from '../../models/enums';
import { GameState } from '../../models/game-state.model';
import { ChronicleEntry, HudData } from '../../models/hud.model';
import { FxTimelineService } from '../../services/fx-timeline.service';
import { GameStateService } from '../../services/game-state.service';
import { HudService } from '../../services/hud.service';
import { MazeRenderService } from '../../services/maze-render.service';
import { SoundService } from '../../services/sound.service';
import { SpriteService } from '../../services/sprite.service';
import { CompassComponent } from '../compass/compass.component';

const EFFECT_LABEL: Record<string, string> = { SUN_BLESSED: '☀ Sun-Blessed', LAMP_GUTTER: '🕯 Lamp Gutter' };

/**
 * Event-fed HUD. Every Depths number (Soul, Rift charges, cooldowns, effects) comes from HudDto.status, which the server builds
 * from HeroStatusEvent through HudProjector. The client displays it and never computes it.
 */
@Component({
  selector: 'app-hud',
  standalone: true,
  imports: [CommonModule, CompassComponent],
  templateUrl: './hud.component.html',
  styleUrl: './hud.component.scss'
})
export class HudComponent implements AfterViewInit, OnDestroy {
  @ViewChild('gun') gunRef?: ElementRef<HTMLElement>;

  hud$: Observable<HudData | null>;
  gameState$: Observable<GameState | null>;
  chronicle$: Observable<ChronicleEntry[]>;
  statusBanner$: Observable<string>;
  gunPulse = false;
  private sub?: Subscription;

  constructor(
    private gameStateService: GameStateService,
    private hudService: HudService,
    private router: Router,
    private fx: FxTimelineService,
    public sprites: SpriteService,
    public mazeRender: MazeRenderService,
    public sound: SoundService
  ) {
    this.hud$ = this.gameStateService.hud;
    this.gameState$ = this.gameStateService.gameState;
    this.chronicle$ = this.hudService.chronicle;
    this.statusBanner$ = this.hudService.statusBanner;
  }

  ngAfterViewInit(): void {
    // the lapis spark from ArtifactCharged flies to this icon
    this.fx.registerAnchor('hudGun', this.gunRef?.nativeElement ?? null);
    this.sub = this.fx.gunPulse$.subscribe(() => {
      this.gunPulse = true;
      setTimeout(() => (this.gunPulse = false), 450);
    });
  }

  ngOnDestroy(): void {
    this.fx.registerAnchor('hudGun', null);
    this.sub?.unsubscribe();
  }

  heartSlots(lives: number, maxLives = 5): boolean[] {
    return Array.from({ length: maxLives }, (_, i) => i < lives);
  }

  pips(n: number, max: number): boolean[] {
    return Array.from({ length: Math.max(0, max) }, (_, i) => i < n);
  }

  /** Sprite frame style for atlas icons (frame 0 = full, 1 = empty). */
  icon(key: string, full: boolean, scale = 2): Record<string, string> {
    return this.sprites.style(key, { scale, frame: full ? 0 : 1 });
  }

  gunStyle(charges: number): Record<string, string> {
    return this.sprites.style(charges > 0 ? 'rift_gun' : 'rift_gun_empty', { scale: 3 });
  }

  effectLabel(id: string): string {
    return EFFECT_LABEL[id] ?? id;
  }

  move(dir: Direction): void { this.gameStateService.move(dir); }
  act(spec: ActionSpec): void { this.gameStateService.act(spec); }
  dash(facing: Direction | undefined): void { this.act({ type: 'DASH', direction: facing ?? 'RIGHT' }); }
  restart(): void { this.gameStateService.restart(); }
  backToMenu(): void { void this.router.navigate(['/']); }
}
