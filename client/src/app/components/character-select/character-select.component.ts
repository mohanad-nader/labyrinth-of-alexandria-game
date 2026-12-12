import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Subscription } from 'rxjs';
import { CharacterManifest } from '../../models/character.model';
import { CharacterService } from '../../services/character.service';

/** Hero slots: idle_down portrait, walk preview on hover, name + author as tooltip. Saves with CharacterService.select(). */
@Component({
  selector: 'app-character-select',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="roster" role="radiogroup" aria-label="Choose your explorer">
      @for (c of roster; track c.id) {
        <button type="button" class="slot" role="radio" [attr.aria-checked]="selected === c.id" [class.selected]="selected === c.id"
                [title]="c.name + ' — ' + c.author" [attr.aria-label]="c.name"
                (click)="pick(c)" (mouseenter)="hover(c, true)" (mouseleave)="hover(c, false)" (focus)="hover(c, true)" (blur)="hover(c, false)">
          <img [src]="frameSrc(c)" [alt]="c.name" draggable="false" />
          @if (selected === c.id) { <i class="mark" aria-hidden="true"></i> }
        </button>
      } @empty {
        <span class="empty">No characters found in assets/characters/characters.json</span>
      }
      @for (n of lockedSlots; track n) {
        <span class="slot locked" title="More explorers coming soon" aria-hidden="true"><img [src]="lockedArt" alt="" draggable="false" /></span>
      }
    </div>`,
  styles: [`
    .roster { display: flex; gap: 14px; align-items: center; }
    .slot { position: relative; width: 60px; height: 72px; padding: 0; display: flex; align-items: flex-end; justify-content: center; overflow: hidden;
            background: radial-gradient(ellipse at 50% 85%, #3a2a1c 0%, #1a1318 70%); border: 2px solid #8a5b1d; border-radius: 8px; box-shadow: inset 0 0 0 2px rgba(0,0,0,.65); cursor: pointer; transition: transform .12s, filter .12s; filter: brightness(.8); }
    .slot img { height: 112%; margin-bottom: -6px; }
    .slot:hover, .slot:focus-visible { filter: brightness(1.05); transform: translateY(-2px); outline: none; }
    .slot.selected { filter: none; border-color: #ffc54a; box-shadow: inset 0 0 0 2px rgba(0,0,0,.65), 0 0 0 2px rgba(255,197,74,.55), 0 0 16px 3px rgba(255,160,40,.8); }
    .mark { position: absolute; left: 50%; bottom: -7px; width: 12px; height: 12px; transform: translateX(-50%) rotate(45deg); background: #f3cf6a; border: 2px solid #8a5b1d; }
    .slot.locked { cursor: default; filter: grayscale(1) brightness(.35); }
    .slot.locked:hover { transform: none; filter: grayscale(1) brightness(.35); }
    .empty { color: var(--text-muted); font-size: 0.85rem; }
  `]
})
export class CharacterSelectComponent implements OnInit, OnDestroy {
  roster: CharacterManifest[] = [];
  /** The menu art shows four hero slots; slots beyond the roster are drawn locked. */
  readonly lockedArt = 'assets/game-menu/characters/explorer-idle-front.png';
  get lockedSlots(): number[] { return Array.from({ length: Math.max(0, 4 - this.roster.length) }, (_, i) => i); }
  selected = '';
  private frames = new Map<string, number>();
  private timers = new Map<string, ReturnType<typeof setInterval>>();
  private sub?: Subscription;

  constructor(private characters: CharacterService) {}

  async ngOnInit(): Promise<void> {
    this.sub = this.characters.selected$.subscribe(id => (this.selected = id));
    try { this.roster = await this.characters.roster(); } catch { this.roster = []; }
  }

  ngOnDestroy(): void {
    this.sub?.unsubscribe();
    this.timers.forEach(t => clearInterval(t));
  }

  pick(c: CharacterManifest): void {
    this.characters.select(c.id);
  }

  frameSrc(c: CharacterManifest): string {
    const hovering = this.timers.has(c.id);
    const anim = this.characters.resolve(c, hovering ? 'walk_down' : 'idle_down');
    if (!anim.frames.length) return '';
    return anim.frames[(hovering ? this.frames.get(c.id) ?? 0 : 0) % anim.frames.length];
  }

  hover(c: CharacterManifest, on: boolean): void {
    const existing = this.timers.get(c.id);
    if (existing) { clearInterval(existing); this.timers.delete(c.id); }
    this.frames.set(c.id, 0);
    if (on) this.timers.set(c.id, setInterval(() => this.frames.set(c.id, (this.frames.get(c.id) ?? 0) + 1), 110));
  }
}
