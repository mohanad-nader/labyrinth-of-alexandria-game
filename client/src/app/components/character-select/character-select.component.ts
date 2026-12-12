import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Subscription } from 'rxjs';
import { CharacterManifest } from '../../models/character.model';
import { CharacterService } from '../../services/character.service';

/** Carousel of roster cards: idle_down looping, walk preview on hover, name + author. Saves with CharacterService.select(). */
@Component({
  selector: 'app-character-select',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="roster" role="radiogroup" aria-label="Choose your explorer">
      @for (c of roster; track c.id) {
        <button type="button" class="card" role="radio" [attr.aria-checked]="selected === c.id" [class.selected]="selected === c.id"
                (click)="pick(c)" (mouseenter)="hover(c, true)" (mouseleave)="hover(c, false)" (focus)="hover(c, true)" (blur)="hover(c, false)">
          <span class="portrait"><img [src]="frameSrc(c)" [alt]="c.name" /></span>
          <strong>{{ c.name }}</strong>
          <small>by {{ c.author }}</small>
        </button>
      } @empty {
        <span class="empty">No characters found in assets/characters/characters.json</span>
      }
    </div>`,
  styles: [`
    .roster { display: flex; gap: 10px; overflow-x: auto; padding: 4px 2px 8px; scroll-snap-type: x proximity; }
    .card { flex: 0 0 132px; scroll-snap-align: start; display: flex; flex-direction: column; align-items: center; gap: 2px; padding: 10px 8px; background: var(--bg-panel); color: var(--text-sand); border: 1px solid rgba(255,255,255,0.14); border-radius: 10px; cursor: pointer; }
    .card.selected { border-color: var(--gold); background: rgba(212,175,55,0.12); }
    .card small { color: var(--text-muted); font-size: 0.72rem; }
    .portrait { width: 80px; height: 112px; display: flex; align-items: flex-end; justify-content: center; }
    .portrait img { max-width: 100%; max-height: 100%; image-rendering: auto; }
    .empty { color: var(--text-muted); font-size: 0.85rem; }
  `]
})
export class CharacterSelectComponent implements OnInit, OnDestroy {
  roster: CharacterManifest[] = [];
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
