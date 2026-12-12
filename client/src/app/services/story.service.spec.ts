import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, convertToParamMap, Router, UrlSegment, UrlTree } from '@angular/router';
import { INTRO_VERSION, introGuard, StoryService } from './story.service';

const flag = `labyrinth.story.intro.seen.v${INTRO_VERSION}`;

describe('StoryService (first-run rule)', () => {
  let story: StoryService;
  beforeEach(() => { localStorage.removeItem(flag); story = TestBed.inject(StoryService); });
  afterEach(() => localStorage.removeItem(flag));

  it('has not seen the intro on a fresh browser', () => expect(story.hasSeen('intro', INTRO_VERSION)).toBeFalse());

  it('markSeen persists under the versioned key', () => {
    story.markSeen('intro', INTRO_VERSION);
    expect(localStorage.getItem(flag)).toBe('1');
    expect(story.hasSeen('intro', INTRO_VERSION)).toBeTrue();
  });

  it('bumping the version shows the story once more for everyone', () => {
    story.markSeen('intro', 1);
    expect(story.hasSeen('intro', 2)).toBeFalse();
    localStorage.removeItem('labyrinth.story.intro.seen.v1');
  });

  it('survives localStorage throwing (private mode): it simply replays next time', () => {
    const get = spyOn(Storage.prototype, 'getItem').and.throwError('denied');
    const set = spyOn(Storage.prototype, 'setItem').and.throwError('denied');
    expect(() => story.markSeen('intro', 1)).not.toThrow();
    expect(story.hasSeen('intro', 1)).toBeFalse();
    expect(get).toHaveBeenCalled(); expect(set).toHaveBeenCalled();
  });
});

describe('introGuard', () => {
  const route = (qp: Record<string, string> = {}) => ({
    queryParamMap: convertToParamMap(qp),
    url: [new UrlSegment('game', {}), new UrlSegment('abc123', {})]
  } as unknown as ActivatedRouteSnapshot);
  const run = (qp?: Record<string, string>) => TestBed.runInInjectionContext(() => introGuard(route(qp), {} as any));
  const reset = () => localStorage.removeItem(flag);
  beforeEach(reset);
  afterEach(reset);

  it('first time: redirects to the cutscene and remembers where to go next', () => {
    const r = run();
    expect(r instanceof UrlTree).toBeTrue();
    const tree = r as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(tree)).toBe('/story/intro?next=%2Fgame%2Fabc123');
  });

  it('after the intro was seen: lets the player straight through', () => {
    TestBed.inject(StoryService).markSeen('intro', INTRO_VERSION);
    expect(run()).toBeTrue();
  });

  it('?intro=skip bypasses it (Karma, video recording) without setting the flag', () => {
    expect(run({ intro: 'skip' })).toBeTrue();
    expect(localStorage.getItem(flag)).toBeNull();
  });
});
