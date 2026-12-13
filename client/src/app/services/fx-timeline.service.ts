import { Injectable } from '@angular/core';
import { Subject } from 'rxjs';
import { GameEventDto, RiftBoltDto } from '../models/game-state.model';
import { CameraService } from './camera.service';

/** Sentinel target: "fly to the Rift Gun icon in the HUD". The overlay resolves it from the registered DOM anchor. */
export const HUD_GUN = { x: -1, y: -1 } as const;

export interface SpawnRequest {
  key: string;                // atlas animation key
  x: number;                  // tile coordinates (fractional allowed)
  y: number;
  rot?: number;               // radians
  toX?: number;
  toY?: number;
  ms?: number;
}

export type OverlayCommand = 'rocks' | 'dust' | 'flashRed' | 'desat' | 'vignettePulse';
export type HeroAnimName = 'strike' | 'dash' | 'parry' | 'focus' | 'hurt' | 'blessing' | 'fire' | 'walk' | 'special' | 'victory' | 'death';

export interface HeroAnimRequest {
  name: HeroAnimName;
  ms: number;
  dir?: string;               // direction for walk
}

/** Every event type in the C0 catalogue (Part 14.4 + the nine originals). fx-coverage.spec.ts checks it against the handlers. */
export const KNOWN_EVENT_TYPES: readonly string[] = [
  'GameStarted', 'HeroMoved', 'LifeLost', 'GemCollected', 'TeleportedThroughLoophole', 'EnemyMoved', 'GemSpawned', 'TurnCompleted', 'GameEnded',
  'Dashed', 'Struck', 'WallBroken', 'RubbleCleared', 'ParryStance', 'Parried', 'EnemySlain', 'EnemyRespawned', 'Focused', 'ArtifactCharged',
  'RiftFired', 'PickupSpawned', 'PickupCollected', 'EffectApplied', 'EffectExpired', 'CaveInWarned', 'CaveInStruck', 'HeroStatus',
  'ShadeSpawned', 'ShadeReclaimed'
];

/** Events that deliberately have no visual of their own. The coverage spec accepts a type that is here OR has a handler. */
export const NO_FX_NEEDED: readonly string[] = [
  'GameStarted',    // the area title card and camera snap cover it
  'EnemyMoved',     // enemies tween with CSS transitions from the new authoritative state
  'TurnCompleted',  // bookkeeping for the HUD only
  'HeroStatus'      // HUD numbers only, delivered through HudProjector
];

/** Normal turns stay inside this many ms of waiting; cinematic ones (Focus, game end) get the larger budget. */
export const TURN_BUDGET_MS = 280;
export const CINEMATIC_BUDGET_MS = 700;

type Handler = (d: any) => number;

/**
 * Presentation only. Reads the server's event list and PERFORMS it; decides nothing.
 * Law 1: the server decides outcomes. Law 2: input is never locked (skip() ends the wait early). Law 3: <= 280 ms per normal turn.
 */
@Injectable({ providedIn: 'root' })
export class FxTimelineService {
  readonly shake$ = new Subject<{ amp: number; ms: number }>();
  readonly hitStop$ = new Subject<number>();                 // sprite clocks pause for N ms
  readonly spawn$ = new Subject<SpawnRequest>();
  readonly overlay$ = new Subject<OverlayCommand>();
  readonly heroAnim$ = new Subject<HeroAnimRequest>();       // drives the character sprite (cosmetic)
  readonly enemyFlash$ = new Subject<string>();              // enemy id: white flash
  readonly gunPulse$ = new Subject<void>();                  // HUD Rift Gun icon pulses

  /** True while a hit-stop is running: sprite clocks must not advance. */
  frozen = false;
  private frozenTimer: ReturnType<typeof setTimeout> | null = null;
  private skipFlag = false;
  private wake: (() => void) | null = null;
  private anchors = new Map<string, HTMLElement>();

  constructor(private camera: CameraService) {
    this.hitStop$.subscribe(ms => {
      this.frozen = true;
      if (this.frozenTimer) clearTimeout(this.frozenTimer);
      this.frozenTimer = setTimeout(() => { this.frozen = false; this.frozenTimer = null; }, ms);
    });
  }

  registerAnchor(name: string, el: HTMLElement | null): void {
    if (el) this.anchors.set(name, el); else this.anchors.delete(name);
  }

  anchor(name: string): HTMLElement | undefined {
    return this.anchors.get(name);
  }

  private pos(d: any): { x: number; y: number } {
    return { x: d?.x ?? 0, y: d?.y ?? 0 };
  }

  private angle(from: { x: number; y: number }, to: { x: number; y: number }): number {
    return Math.atan2(to.y - from.y, to.x - from.x);
  }

  /** Each handler fires effects and returns how many ms the next event should wait (0 = don't block). */
  private handlers: Record<string, Handler> = {
    HeroMoved: d => {
      this.heroAnim$.next({ name: 'walk', ms: 90, dir: d.direction });
      if (d.from) this.spawn$.next({ key: 'dust_puff', ...this.pos(d.from), ms: 250 });
      return 0;
    },
    Dashed: d => {
      this.heroAnim$.next({ name: 'dash', ms: 160 });
      this.spawn$.next({ key: 'dash_trail', ...this.pos(d.from), rot: this.angle(d.from, d.to) });
      this.shake$.next({ amp: 2, ms: 80 });
      return 70;
    },
    Struck: d => {
      this.heroAnim$.next({ name: 'strike', ms: 240 });
      this.spawn$.next({ key: 'slash', ...this.pos(d.target), rot: this.angle(d.from, d.target) });
      if (d.result === 'ENEMY') {
        this.hitStop$.next(70);
        this.shake$.next({ amp: 3, ms: 90 });
        this.spawn$.next({ key: 'spark', ...this.pos(d.target), ms: 300 });
        if (d.enemyId) this.enemyFlash$.next(d.enemyId);
        return 70;
      }
      this.shake$.next({ amp: 1, ms: 70 });          // a whiff has a visible cost
      return 0;
    },
    WallBroken: d => {
      this.rockBurst(d.pos, 4);
      this.spawn$.next({ key: 'dust_puff', ...this.pos(d.pos), ms: 400 });
      this.shake$.next({ amp: 4, ms: 120 });
      return 0;
    },
    RubbleCleared: d => { this.rockBurst(d.pos, 2); return 0; },
    ParryStance: _ => { this.heroAnim$.next({ name: 'parry', ms: 280 }); return 0; },
    Parried: d => {
      this.heroAnim$.next({ name: 'parry', ms: 280 });
      this.spawn$.next({ key: 'parry_ring', ...this.pos(d.pos) });
      this.overlay$.next('desat');
      this.hitStop$.next(90);
      return 90;
    },
    EnemySlain: d => {
      if (d.enemyId) this.enemyFlash$.next(d.enemyId);
      for (let i = 0; i < 4; i++) {
        const a = (i / 4) * Math.PI * 2;
        this.spawn$.next({ key: 'spark', ...this.pos(d.pos), toX: d.pos.x + Math.cos(a) * 0.9, toY: d.pos.y + Math.sin(a) * 0.9, ms: 280 });
      }
      return 0;
    },
    EnemyRespawned: d => { this.spawn$.next({ key: 'spark', ...this.pos(d.pos), ms: 400 }); return 0; },
    Focused: _ => {
      this.heroAnim$.next({ name: 'focus', ms: 700 });
      const h = this.camera.heroTile;
      for (let i = 0; i < 6; i++) {                              // orbs gather into the hero
        const a = (i / 6) * Math.PI * 2;
        this.spawn$.next({ key: 'spark', x: h.x + Math.cos(a) * 1.4, y: h.y + Math.sin(a) * 1.4, toX: h.x, toY: h.y, ms: 500 });
      }
      return 500;                                                // the one deliberately slow action
    },
    ArtifactCharged: d => {
      this.spawn$.next({ key: 'spark', ...this.pos(d.gemPos), toX: HUD_GUN.x, toY: HUD_GUN.y, ms: 350 });   // lapis streak to the HUD gun icon
      setTimeout(() => this.gunPulse$.next(), 350);
      return 0;
    },
    RiftFired: d => {
      this.heroAnim$.next({ name: 'fire', ms: 200 });
      let slowest = 0;
      for (const bolt of (d.bolts ?? []) as RiftBoltDto[]) {
        if (bolt.path.length === 0) continue;                    // wall right next to the hero: nothing to draw
        const ms = Math.min(bolt.path.length * 40, 240);
        slowest = Math.max(slowest, ms);
        this.spawn$.next({ key: 'rift_bolt', ...this.pos(d.from), toX: bolt.impact.x, toY: bolt.impact.y, rot: this.angle(d.from, bolt.impact), ms });
        setTimeout(() => this.spawn$.next({ key: 'rift_impact', ...this.pos(bolt.impact) }), ms);
        if (bolt.dest) setTimeout(() => this.spawn$.next({ key: 'spark', ...this.pos(bolt.dest), ms: 350 }), ms + 120);
      }
      this.shake$.next({ amp: 3, ms: 100 });
      return slowest;
    },
    PickupSpawned: d => { this.spawn$.next({ key: 'spark', ...this.pos(d.pos), ms: 400 }); return 0; },
    PickupCollected: d => {
      for (let i = 0; i < 3; i++) this.spawn$.next({ key: 'spark', ...this.pos(d.pos), toX: d.pos.x + (i - 1) * 0.7, toY: d.pos.y - 0.8, ms: 300 });
      return 0;
    },
    EffectApplied: d => {
      if (d.id === 'SUN_BLESSED') this.heroAnim$.next({ name: 'blessing', ms: 500 });
      if (d.id === 'LAMP_GUTTER') {
        this.overlay$.next('vignettePulse');
        const h = this.camera.heroTile;
        this.spawn$.next({ key: 'dust_puff', x: h.x, y: h.y, ms: 400 });      // cough burst; the radius itself eases in the lighting layer
      }
      return 0;
    },
    EffectExpired: _ => 0,                                           // the lighting layer eases the radius back on its own
    CaveInWarned: _ => { this.shake$.next({ amp: 1, ms: 300 }); return 0; },
    CaveInStruck: d => {
      const cells = d?.rubbleCells ?? d?.collapsedCells ?? [];
      for (const pos of cells) {
        this.rockBurst(pos, 4);
        this.spawn$.next({ key: 'dust_puff', ...this.pos(pos), ms: 420 });
      }
      this.overlay$.next('dust');
      this.shake$.next({ amp: 5, ms: 180 });
      return 0;
    },
    LifeLost: _ => {
      this.heroAnim$.next({ name: 'hurt', ms: 400 });
      this.overlay$.next('flashRed');
      this.hitStop$.next(100);
      this.overlay$.next('vignettePulse');
      return 100;
    },
    GemCollected: d => { this.spawn$.next({ key: 'spark', ...this.pos(d.position), ms: 300 }); return 0; },
    GemSpawned: d => { this.spawn$.next({ key: 'spark', ...this.pos(d.position), ms: 400 }); return 0; },
    TeleportedThroughLoophole: d => {
      this.spawn$.next({ key: 'spark', ...this.pos(d.from), ms: 300 });
      this.spawn$.next({ key: 'spark', ...this.pos(d.to), ms: 300 });
      return 0;
    },
    GameEnded: d => { if (d.result === 'LOST') this.overlay$.next('vignettePulse'); return 0; },
    ShadeSpawned: d => { this.spawn$.next({ key: 'shade', ...this.pos(d.pos), ms: 600 }); return 0; },
    ShadeReclaimed: d => { this.spawn$.next({ key: 'spark', ...this.pos(d.pos), ms: 400 }); return 0; }
  };

  /** Event types that have a handler. */
  handledTypes(): string[] {
    return Object.keys(this.handlers);
  }

  /** True if this event type is either handled or explicitly listed as "no FX needed". */
  isCovered(type: string): boolean {
    return type in this.handlers || NO_FX_NEEDED.includes(type);
  }

  private rockBurst(pos: { x: number; y: number } | undefined, n: number): void {
    if (!pos) return;
    for (let i = 0; i < n; i++) {
      const a = (i / n) * Math.PI * 2 + 0.4;
      this.spawn$.next({ key: 'rock', ...this.pos(pos), toX: pos.x + Math.cos(a) * 1.1, toY: pos.y + Math.sin(a) * 1.1 - 0.2, ms: 320 });
    }
  }

  /** A new input arrived while we were still waiting: stop waiting, keep the effects already fired. */
  skip(): void {
    this.skipFlag = true;
    this.wake?.();
  }

  private sleep(ms: number): Promise<void> {
    return new Promise<void>(resolve => {
      const t = setTimeout(() => { this.wake = null; resolve(); }, ms);
      this.wake = () => { clearTimeout(t); this.wake = null; resolve(); };
    });
  }

  async play(events: GameEventDto[] | undefined | null): Promise<void> {
    if (!events?.length) return;
    this.skipFlag = false;
    let budget = events.some(e => e.type === 'Focused' || e.type === 'GameEnded') ? CINEMATIC_BUDGET_MS : TURN_BUDGET_MS;
    for (const e of events) {
      const ms = Math.min(this.handlers[e.type]?.(e.data ?? {}) ?? 0, budget);
      if (ms > 0 && !this.skipFlag) {
        await this.sleep(ms);
        budget -= ms;
      }
    }
  }
}
