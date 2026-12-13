import { Injectable } from '@angular/core';

/** Zero-dependency Web Audio synth. Every sound is a couple of oscillator blips, so there are no audio files to ship. */
@Injectable({ providedIn: 'root' })
export class SoundService {
  private ctx: AudioContext | null = null;
  muted = false;

  toggleMute(): boolean {
    this.muted = !this.muted;
    return this.muted;
  }

  playStep(): void     { this.tone(160, 0.05, 'triangle', 0.06); }
  playMenuClick(): void { this.tone(520, 0.045, 'triangle', 0.07); }
  playBump(): void     { this.tone(95,  0.09, 'sawtooth', 0.08); }
  playGem(): void      { this.tone(660, 0.09, 'sine', 0.12); setTimeout(() => this.tone(880, 0.14, 'sine', 0.12), 70); }
  playTeleport(): void { this.tone(420, 0.12, 'sine', 0.1); setTimeout(() => this.tone(720, 0.18, 'triangle', 0.1), 80); }
  playDamage(): void   { this.tone(180, 0.14, 'sawtooth', 0.16); setTimeout(() => this.tone(110, 0.25, 'sawtooth', 0.15), 90); }
  playWin(): void      { [523, 659, 784, 1046].forEach((f, i) => setTimeout(() => this.tone(f, 0.18, 'triangle', 0.14), i * 95)); }
  playLose(): void     { [280, 220, 175, 130].forEach((f, i) => setTimeout(() => this.tone(f, 0.22, 'sawtooth', 0.12), i * 120)); }

  // ---- v2 actions ----
  playDash(): void     { this.tone(300, 0.07, 'triangle', 0.08); setTimeout(() => this.tone(520, 0.08, 'triangle', 0.07), 40); }
  playStrike(hit: boolean): void { this.tone(hit ? 140 : 220, hit ? 0.12 : 0.07, 'square', hit ? 0.12 : 0.05); }
  playCrack(): void    { this.tone(80, 0.18, 'sawtooth', 0.14); setTimeout(() => this.tone(60, 0.22, 'square', 0.1), 60); }
  playParry(): void    { this.tone(1100, 0.08, 'triangle', 0.1); setTimeout(() => this.tone(1650, 0.14, 'sine', 0.08), 50); }
  playFocus(): void    { [330, 392, 494, 659].forEach((f, i) => setTimeout(() => this.tone(f, 0.16, 'sine', 0.08), i * 110)); }
  playCharge(): void   { this.tone(760, 0.1, 'sine', 0.09); setTimeout(() => this.tone(1140, 0.16, 'sine', 0.09), 90); }
  playRift(): void     { this.tone(900, 0.05, 'sawtooth', 0.08); setTimeout(() => this.tone(240, 0.22, 'sawtooth', 0.1), 50); }
  playRumble(): void   { this.tone(48, 0.5, 'sawtooth', 0.12); }
  playCaveIn(): void   { this.tone(55, 0.45, 'sawtooth', 0.2); setTimeout(() => this.tone(38, 0.5, 'square', 0.14), 80); }
  playBless(): void    { [523, 784, 1046].forEach((f, i) => setTimeout(() => this.tone(f, 0.2, 'sine', 0.1), i * 90)); }
  playEmpty(): void    { this.tone(110, 0.08, 'square', 0.06); }

  private tone(freq: number, durationSec: number, type: OscillatorType, gainVal: number): void {
    if (this.muted || typeof window === 'undefined') return;
    try {
      const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
      if (!AudioCtx) return;
      if (!this.ctx) this.ctx = new AudioCtx();
      if (this.ctx.state === 'suspended') void this.ctx.resume();

      const osc = this.ctx.createOscillator();
      const gain = this.ctx.createGain();
      osc.type = type;
      osc.frequency.setValueAtTime(freq, this.ctx.currentTime);
      gain.gain.setValueAtTime(gainVal, this.ctx.currentTime);
      gain.gain.exponentialRampToValueAtTime(0.001, this.ctx.currentTime + durationSec);
      osc.connect(gain);
      gain.connect(this.ctx.destination);
      osc.start();
      osc.stop(this.ctx.currentTime + durationSec);
    } catch {
      // Ignore browser autoplay restrictions gracefully
    }
  }
}
