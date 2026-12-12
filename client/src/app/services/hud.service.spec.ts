import { TestBed } from '@angular/core/testing';
import { GameEventDto } from '../models/game-state.model';
import { ChronicleEntry } from '../models/hud.model';
import { HudService } from './hud.service';
import { SoundService } from './sound.service';

const ev = (type: string, data: Record<string, any> = {}): GameEventDto => ({ type, timestamp: 0, data });

describe('HudService', () => {
  let hud: HudService; let log: ChronicleEntry[]; let sound: jasmine.SpyObj<SoundService>;
  beforeEach(() => {
    sound = jasmine.createSpyObj('SoundService', ['playStep', 'playBump', 'playGem', 'playTeleport', 'playDamage', 'playWin', 'playLose', 'playDash', 'playStrike', 'playCrack',
      'playParry', 'playFocus', 'playCharge', 'playRift', 'playRumble', 'playCaveIn', 'playBless', 'playEmpty']);
    TestBed.configureTestingModule({ providers: [{ provide: SoundService, useValue: sound }] });
    hud = TestBed.inject(HudService);
    hud.chronicle.subscribe(c => (log = c));
  });

  it('writes a chronicle line for original and v2 events', () => {
    hud.processTurnEvents([ev('LifeLost', { cause: 'WELL', currentLives: 2 }), ev('ArtifactCharged', { charges: 2, max: 3 }), ev('CaveInWarned', { turnsLeft: 2 })], 9);
    const texts = log.map(l => l.text).join(' | ');
    expect(texts).toContain('Life lost (WELL)');
    expect(texts).toContain('Rift Gun charged (2/3)');
    expect(texts).toContain('2 turns to move');
    expect(sound.playCharge).toHaveBeenCalled();
    expect(sound.playRumble).toHaveBeenCalled();
  });

  it('a plain step plays the footstep only when nothing more specific played', () => {
    hud.processTurnEvents([ev('HeroMoved', {})], 1);
    expect(sound.playStep).toHaveBeenCalled();
    sound.playStep.calls.reset();
    hud.processTurnEvents([ev('HeroMoved', {}), ev('GemCollected', { currentLives: 3 })], 2);
    expect(sound.playStep).not.toHaveBeenCalled();
  });

  it('keeps only the 8 newest chronicle lines', () => {
    for (let i = 0; i < 12; i++) hud.processTurnEvents([ev('GemSpawned', {})], i);
    expect(log.length).toBe(8);
  });

  it('a rejected action shows the server text and plays the "no" sound; reset clears everything', () => {
    let banner = '';
    hud.statusBanner.subscribe(b => (banner = b));
    hud.showRejected('Not enough Soul');
    expect(banner).toBe('Not enough Soul');
    expect(sound.playEmpty).toHaveBeenCalled();
    hud.showBlockedMove('');
    expect(banner).toContain('turn not consumed');
    hud.processTurnEvents([ev('GemSpawned')], 1);
    hud.reset();
    expect(log).toEqual([]);
    expect(banner).toBe('');
  });

  it('flash effect is raised for damage and cleared again', (done) => {
    let flash = 'none'; hud.flashEffect.subscribe(f => (flash = f));
    hud.processTurnEvents([ev('LifeLost', { cause: 'ENEMY', currentLives: 1 })], 3);
    expect(flash).toBe('damage');
    setTimeout(() => { expect(flash).toBe('none'); done(); }, 400);
  });
});
