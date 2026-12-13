import { Injectable } from '@angular/core';
import { BehaviorSubject } from 'rxjs';
import { GameEventDto, RiftBoltDto } from '../models/game-state.model';
import { ChronicleEntry } from '../models/hud.model';
import { SoundService } from './sound.service';

type Flash = 'none' | 'damage' | 'portal' | 'gem';

/** Event-driven HUD reactions: chronicle lines, border flashes and sounds. Reads events, never rules. */
@Injectable({ providedIn: 'root' })
export class HudService {
  private readonly flashEffect$ = new BehaviorSubject<Flash>('none');
  private readonly chronicle$ = new BehaviorSubject<ChronicleEntry[]>([]);
  private readonly statusBanner$ = new BehaviorSubject<string>('');

  readonly flashEffect = this.flashEffect$.asObservable();
  readonly chronicle = this.chronicle$.asObservable();
  readonly statusBanner = this.statusBanner$.asObservable();

  constructor(private sound: SoundService) {}

  reset(): void {
    this.chronicle$.next([]);
    this.statusBanner$.next('');
    this.flashEffect$.next('none');
  }

  showBlockedMove(message: string): void {
    this.sound.playBump();
    this.statusBanner$.next(message || 'Stone wall blocks your path: turn not consumed');
  }

  /** Server said no to an action (cooldown, empty Rift Gun, not enough Soul...). Same rule: no turn consumed. */
  showRejected(message: string): void {
    this.sound.playEmpty();
    this.statusBanner$.next(message || 'That action is not available right now: turn not consumed');
  }

  processTurnEvents(events: GameEventDto[], turnNumber: number): void {
    this.statusBanner$.next('');
    const entries: ChronicleEntry[] = [...this.chronicle$.value];
    let triggeredEffect: Flash = 'none';
    let playedSpecificSound = false;
    const say = (kind: ChronicleEntry['kind'], text: string) => entries.unshift({ turn: turnNumber, kind, text });
    const played = () => { playedSpecificSound = true; };

    for (const ev of events) {
      const d = ev.data ?? {};
      switch (ev.type) {
        case 'GameStarted':
          entries.unshift({ turn: 0, kind: 'info', text: `Entered catacombs on ${d['levelId']}` });
          break;
        case 'LifeLost':
          triggeredEffect = 'damage';
          this.sound.playDamage(); played();
          say('danger', `Life lost (${d['cause']})! Returned to entrance (${d['currentLives']} left)`);
          break;
        case 'GemCollected':
          if (triggeredEffect === 'none') triggeredEffect = 'gem';
          this.sound.playGem(); played();
          say('gem', `Found Lapis Relic! Vitality: ${d['currentLives']}`);
          break;
        case 'TeleportedThroughLoophole':
          if (triggeredEffect === 'none') triggeredEffect = 'portal';
          this.sound.playTeleport(); played();
          say('portal', `Loophole hurled you to (${d['to']?.x},${d['to']?.y})!`);
          break;
        case 'GemSpawned':
          say('gem', 'A gem glints somewhere in the dark...');
          break;
        case 'GameEnded':
          if (d['result'] === 'WON') {
            this.sound.playWin();
            say('win', 'Escaped into Alexandrian daylight!');
          } else {
            this.sound.playLose();
            say('danger', 'The labyrinth claimed you.');
          }
          played();
          break;

        // ---- v2 "Depths" events ----
        case 'Dashed':
          this.sound.playDash(); played();
          say('depths', `Dashed to (${d['to']?.x},${d['to']?.y})${d['slain']?.length ? ` and slew ${d['slain'].length}` : ''}`);
          break;
        case 'Struck':
          this.sound.playStrike(d['result'] === 'ENEMY'); played();
          if (d['result'] === 'ENEMY') say('depths', 'Strike! The sentinel reels.');
          else if (d['result'] === 'WHIFF') say('depths', 'Your strike hit only air.');
          break;
        case 'WallBroken':
          this.sound.playCrack(); played();
          say('depths', `Wall broken (${d['chargesLeft']} pickaxe charges left)`);
          break;
        case 'RubbleCleared':
          this.sound.playCrack(); played();
          say('depths', 'Rubble cleared.');
          break;
        case 'Parried':
          this.sound.playParry(); played();
          say('depths', `Parried! ${d['enemyId'] ?? 'Sentinel'} stunned for ${d['turns']} turns.`);
          break;
        case 'EnemySlain':
          say('depths', `${d['enemyId'] ?? 'Sentinel'} shattered.`);
          break;
        case 'EnemyRespawned':
          say('danger', `${d['enemyId'] ?? 'A sentinel'} stirs again.`);
          break;
        case 'Focused':
          this.sound.playFocus(); played();
          say('depths', `Focused: vitality ${d['lives']}`);
          break;
        case 'ArtifactCharged':
          this.sound.playCharge(); played();
          say('depths', `Rift Gun charged (${d['charges']}/${d['max']})`);
          break;
        case 'RiftFired': {
          this.sound.playRift(); played();
          const banished = ((d['bolts'] ?? []) as RiftBoltDto[]).filter(b => b.result === 'BANISHED');
          say('depths', banished.length
            ? `Rift bolts banished ${banished.map(b => b.enemyId ?? 'a sentinel').join(', ')}!`
            : 'The rift bolts fizzled.');
          break;
        }
        case 'PickupSpawned':
          say('gem', `${d['kind'] === 'ANKH' ? 'An Ankh' : 'A pickaxe'} glints nearby.`);
          break;
        case 'PickupCollected':
          this.sound.playBless(); played();
          say('depths', d['kind'] === 'ANKH' ? 'Ankh taken: Sun-Blessed!' : `Pickaxe taken (${d['pickaxeCharges']} charges)`);
          break;
        case 'EffectApplied':
          say('depths', d['id'] === 'LAMP_GUTTER' ? `Dust chokes your lamp (${d['turns']} turns).` : `${d['id']} for ${d['turns']} turns.`);
          break;
        case 'EffectExpired':
          say('info', d['id'] === 'LAMP_GUTTER' ? 'Your lamp burns bright again.' : `${d['id']} faded.`);
          break;
        case 'CaveInWarned':
          this.sound.playRumble(); played();
          say('danger', `The ceiling groans: ${d['turnsLeft']} turns to move!`);
          break;
        case 'CaveInStruck':
          this.sound.playCaveIn(); played();
          say('danger', d['crushedHero'] ? 'Crushed by falling rock!' : 'Cave-in! You got clear.');
          break;
        case 'ShadeSpawned':
          say('depths', 'Your shade lingers where you fell.');
          break;
        case 'ShadeReclaimed':
          say('depths', 'You reclaimed your shade.');
          break;
      }
    }

    if (!playedSpecificSound && events.some(e => e.type === 'HeroMoved')) {
      this.sound.playStep();
    }

    this.chronicle$.next(entries.slice(0, 8));
    if (triggeredEffect !== 'none') {
      this.flashEffect$.next(triggeredEffect);
      setTimeout(() => this.flashEffect$.next('none'), 350);
    }
  }
}
