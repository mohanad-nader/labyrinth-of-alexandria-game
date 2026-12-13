import { Injectable } from '@angular/core';
import { BehaviorSubject } from 'rxjs';
import { CharacterManifest, ResolvedAnimation } from '../models/character.model';

export const CHARACTERS_ROOT = 'assets/characters';
const STORAGE_KEY = 'labyrinth.character';

/**
 * Characters are cosmetic and client-side. A character = a folder of frames + a manifest; the choice is stored in the
 * browser and is never sent to the server. Adding one needs no code: one folder + one line in characters.json.
 */
@Injectable({ providedIn: 'root' })
export class CharacterService {
  readonly selected$ = new BehaviorSubject<string>(this.readSaved() ?? 'smasher') /* roster "default" is applied in roster() when nothing is saved */;
  private cache = new Map<string, CharacterManifest>();
  private rosterPromise: Promise<CharacterManifest[]> | null = null;
  /** Filled once the roster has loaded, so a re-created screen can render it on its very first frame (no empty flash). */
  cachedRoster: CharacterManifest[] | null = null;

  private readSaved(): string | null {
    try { return localStorage.getItem(STORAGE_KEY); } catch { return null; }
  }

  roster(): Promise<CharacterManifest[]> {
    if (!this.rosterPromise) this.rosterPromise = this.fetchRoster().then(r => (this.cachedRoster = r), e => { this.rosterPromise = null; throw e; });
    return this.rosterPromise;
  }

  private async fetchRoster(): Promise<CharacterManifest[]> {
    const r = await (await fetch(`${CHARACTERS_ROOT}/characters.json`)).json();
    if (!this.readSaved() && typeof r.default === 'string') this.selected$.next(r.default);
    const all = await Promise.all((r.roster as { id: string; path: string }[]).map(e => this.load(e.id, e.path).catch(() => null)));
    return all.filter((m): m is CharacterManifest => !!m);
  }

  async load(id: string, path = id): Promise<CharacterManifest> {
    const hit = this.cache.get(id);
    if (hit) return hit;
    // roster entries may point at the folder ("smasher") or at the manifest file ("smasher/character.json")
    const dir = path.replace(/\/?character\.json$/, '') || id;
    const m = (await (await fetch(`${CHARACTERS_ROOT}/${dir}/character.json`)).json()) as CharacterManifest;
    this.cache.set(id, m);
    return m;
  }

  /** Test seam: register a manifest without fetching. */
  register(m: CharacterManifest): void {
    this.cache.set(m.id, m);
  }

  select(id: string): void {
    try { localStorage.setItem(STORAGE_KEY, id); } catch { /* private mode: it just resets next visit */ }
    this.selected$.next(id);
  }

  /** Resolve an animation with fallbacks: 'fire' -> 'strike' -> walk_down. Returns URLs only. */
  frames(m: CharacterManifest, name: string, depth = 0): string[] {
    const a = m.animations[name];
    if (a) return a.frames.map(f => `${CHARACTERS_ROOT}/${m.id}/${f}`);
    const fb = m.fallbacks[name] ?? 'walk_down';
    return depth > 3 ? [] : this.frames(m, fb, depth + 1);
  }

  /**
   * Full resolution used by the sprite: fallbacks plus left<->right mirroring when only one side exists.
   * `strike`-style side animations are drawn facing RIGHT; the sprite mirrors them for LEFT itself.
   */
  resolve(m: CharacterManifest, name: string, depth = 0): ResolvedAnimation {
    const direct = m.animations[name];
    if (direct) return this.pack(m, name, direct, false);
    const twin = name.endsWith('_left') ? name.replace('_left', '_right') : name.endsWith('_right') ? name.replace('_right', '_left') : null;
    if (twin && m.animations[twin]) return this.pack(m, twin, m.animations[twin], true);
    const fb = m.fallbacks[name];
    if (fb && depth < 4) return this.resolve(m, fb, depth + 1);
    // last resort: walk_down, then whatever the character has, so a half-finished character never crashes the board
    const any = m.animations['walk_down'] ?? Object.values(m.animations)[0];
    return any ? this.pack(m, 'walk_down', any, false) : { frames: [], fps: 0, loop: true, mirror: false, resolvedName: name };
  }

  private pack(m: CharacterManifest, name: string, a: { frames: string[]; fps: number; loop: boolean }, mirror: boolean): ResolvedAnimation {
    return { frames: a.frames.map(f => `${CHARACTERS_ROOT}/${m.id}/${f}`), fps: a.fps, loop: a.loop, mirror, resolvedName: name };
  }
}
