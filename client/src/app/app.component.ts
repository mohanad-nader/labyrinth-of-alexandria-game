import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { FxOverlayComponent } from './components/fx-overlay/fx-overlay.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, FxOverlayComponent],
  template: `
    <div class="app-shell">
      <header class="app-header">
        <h1>The Labyrinth of Alexandria</h1>
        <span class="subtitle">Catacombs of Kom El-Shoqafa</span>
      </header>
      <main class="app-main">
        <router-outlet></router-outlet>
      </main>
    </div>
    <app-fx-overlay></app-fx-overlay>
  `,
  styles: [`
    .app-shell { max-width: 1500px; margin: 0 auto; padding: 6px 14px 10px; min-height: 100vh; display: flex; flex-direction: column; }
    .app-header { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; margin-bottom: 8px; padding-bottom: 6px; border-bottom: 1px solid rgba(212, 175, 55, 0.22); }
    .app-header h1 { color: var(--gold); font-size: clamp(1.05rem, 2vw, 1.35rem); }
    .subtitle { color: var(--text-muted); font-size: 0.72rem; letter-spacing: 0.14em; text-transform: uppercase; }
    .app-main { flex: 1; min-height: 0; }
  `]
})
export class AppComponent {}
