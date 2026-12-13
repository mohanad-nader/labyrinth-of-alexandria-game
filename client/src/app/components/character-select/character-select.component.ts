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
        <button type="button" class="hero" role="radio" [attr.aria-checked]="selected === c.id" [class.selected]="selected === c.id"
                [title]="c.name" [attr.aria-label]="c.name"
                (click)="pick(c)" (mouseenter)="hover(c, true)" (mouseleave)="hover(c, false)" (focus)="hover(c, true)" (blur)="hover(c, false)">
          <span class="slot">
            <img [src]="frameSrc(c)" [alt]="c.name" [style.filter]="c.tint || null" draggable="false" />
            @if (selected === c.id) { <i class="mark" aria-hidden="true"></i> }
          </span>
          <span class="nm">{{ c.name }}</span>
        </button>
      }
      @if (loaded && !roster.length) {
        <span class="empty">No characters found in assets/characters/characters.json</span>
      }
    </div>`,
  styles: [`
    .roster { display: flex; gap: 16px; align-items: flex-start; justify-content: center; }
    .hero { display: flex; flex-direction: column; align-items: center; gap: 8px; padding: 0; border: 0; background: none; cursor: pointer; }
    .slot { position: relative; width: 118px; height: 142px; display: flex; align-items: flex-end; justify-content: center; overflow: hidden;
            background: radial-gradient(ellipse at 50% 85%, #3a2a1c 0%, #1a1318 70%); border: 3px solid #8a5b1d; border-radius: 10px; box-shadow: inset 0 0 0 2px rgba(0,0,0,.65); transition: transform .12s, filter .12s; filter: brightness(.78); }
    .slot img { height: 112%; margin-bottom: -8px; }
    .hero:hover .slot, .hero:focus-visible .slot { filter: brightness(1.05); transform: translateY(-3px); }
    .hero:focus-visible { outline: none; }
    .hero.selected .slot { filter: none; border-color: #ffc54a; box-shadow: inset 0 0 0 2px rgba(0,0,0,.65), 0 0 0 2px rgba(255,197,74,.55), 0 0 18px 4px rgba(255,160,40,.8); }
    .nm { font: 700 17px 'Cinzel', Georgia, serif; color: #9d94a6; letter-spacing: .03em; text-shadow: 0 2px 0 rgba(0,0,0,.8); }
    .hero.selected .nm, .hero:hover .nm { color: #f3cf6a; }
    .mark { position: absolute; left: 50%; bottom: -8px; width: 14px; height: 14px; transform: translateX(-50%) rotate(45deg); background: #f3cf6a; border: 2px solid #8a5b1d; }
    .empty { color: var(--text-muted); font-size: 0.85rem; }
  `]
})
export class CharacterSelectComponent implements OnInit, OnDestroy {
  roster: CharacterManifest[] = [];
  loaded = false;
  selected = '';
  private frames = new Map<string, number>();
  private timers = new Map<string, ReturnType<typeof setInterval>>();
  private sub?: Subscription;

  constructor(private characters: CharacterService) {
    // synchronous first render when the roster is already cached (screen re-entered)
    this.roster = characters.cachedRoster ?? [];
    this.loaded = !!characters.cachedRoster;
  }

  async ngOnInit(): Promise<void> {
    this.sub = this.characters.selected$.subscribe(id => (this.selected = id));
    try { this.roster = await this.characters.roster(); } catch { this.roster = []; }
    this.loaded = true;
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
    const anim = this.characters.resolve(c, hovering ? 'walk_down' : (c.portrait ?? 'idle_down'));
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
