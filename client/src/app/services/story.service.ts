import { inject, Injectable } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { StoryScript } from '../models/story.model';

/** Bump to replay the story for everyone: the flag name carries the version (labyrinth.story.intro.seen.v2). */
export const INTRO_VERSION = 1;
export const EPILOGUE_VERSION = 1;

const KEY = (id: string, v: number) => `labyrinth.story.${id}.seen.v${v}`;

/** The whole "first run only" rule lives here. localStorage can throw in private mode: then it simply replays next time. */
@Injectable({ providedIn: 'root' })
export class StoryService {
  hasSeen(id: string, v: number): boolean {
    try { return localStorage.getItem(KEY(id, v)) === '1'; } catch { return false; }
  }

  markSeen(id: string, v: number): void {
    try { localStorage.setItem(KEY(id, v), '1'); } catch { /* private mode: it will just replay next time */ }
  }

  /** Test and "reset story" helper. */
  clear(id: string, v: number): void {
    try { localStorage.removeItem(KEY(id, v)); } catch { /* ignore */ }
  }

  async loadScript(id = 'intro'): Promise<StoryScript> {
    const res = await fetch(`assets/story/${id}.json`);
    if (!res.ok) throw new Error(`story ${id} not found`);
    return (await res.json()) as StoryScript;
  }
}

/**
 * First-run guard on the play route: send the player through the cutscene once, then on to the game.
 * `?intro=skip` bypasses it (Karma, video recording).
 */
export const introGuard: CanActivateFn = (route) => {
  const story = inject(StoryService);
  const router = inject(Router);
  if (route.queryParamMap.get('intro') === 'skip' || story.hasSeen('intro', INTRO_VERSION)) return true;
  const next = '/' + route.url.map(s => s.path).join('/');
  return router.createUrlTree(['/story/intro'], { queryParams: { next } });
};
