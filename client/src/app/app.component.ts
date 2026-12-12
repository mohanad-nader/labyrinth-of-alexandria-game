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
        <p class="subtitle">Catacombs of Kom El-Shoqafa</p>
      </header>
      <main class="app-main">
        <router-outlet></router-outlet>
      </main>
    </div>
    <app-fx-overlay></app-fx-overlay>
  `,
  styles: [`
    .app-shell { max-width: 1400px; margin: 0 auto; padding: 16px 20px 32px; }
    .app-header { text-align: center; margin-bottom: 20px; padding-bottom: 12px; border-bottom: 1px solid rgba(212, 175, 55, 0.25); }
    .app-header h1 { color: var(--gold); font-size: clamp(1.5rem, 3vw, 2.3rem); }
    .subtitle { margin: 4px 0 0; color: var(--text-muted); font-size: 0.85rem; letter-spacing: 0.14em; text-transform: uppercase; }
  `]
})
export class AppComponent {}
