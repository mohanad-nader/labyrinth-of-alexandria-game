import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { forkJoin } from 'rxjs';
import { THEME_LABELS } from '../../data/theme-profile';
import { Theme } from '../../models/enums';
import { LevelSummary, MazeSummary } from '../../models/maze.model';
import { GameApiService } from '../../services/game-api.service';
import { GameStateService } from '../../services/game-state.service';
import { CharacterSelectComponent } from '../character-select/character-select.component';

@Component({
  selector: 'app-main-menu',
  standalone: true,
  imports: [CommonModule, FormsModule, CharacterSelectComponent],
  templateUrl: './main-menu.component.html',
  styleUrl: './main-menu.component.scss'
})
export class MainMenuComponent implements OnInit {
  mazes: MazeSummary[] = [];
  levels: LevelSummary[] = [];
  playerName = '';
  selectedMazeId = '';
  selectedLevel = 'EASY';
  seedInput = '';
  depthsMode = true;                 // default on in the UI; sends ruleSet
  loading = true;
  starting = false;
  errorMsg = '';

  constructor(
    private api: GameApiService,
    private gameStateService: GameStateService,
    private router: Router
  ) {}

  ngOnInit(): void {
    forkJoin({ mazes: this.api.getMazes(), levels: this.api.getLevels() }).subscribe({
      next: ({ mazes, levels }) => {
        this.mazes = mazes;
        this.levels = levels;
        if (mazes.length > 0) this.selectedMazeId = mazes[0].id;
        if (levels.length > 0) this.selectedLevel = levels[0].id;
        this.loading = false;
      },
      error: () => {
        this.errorMsg = 'Cannot reach the catacomb server on port 8080. Check that Spring Boot is running.';
        this.loading = false;
      }
    });
  }

  themeLabel(t: Theme | undefined): { name: string; icon: string } {
    return THEME_LABELS[t ?? 'CATACOMB'] ?? THEME_LABELS.CATACOMB;
  }

  replayStory(): void {
    // replay never touches the "seen" flag
    void this.router.navigate(['/story/intro'], { queryParams: { replay: 1 } });
  }

  startGame(): void {
    if (!this.selectedMazeId || this.starting) return;
    this.starting = true;
    this.errorMsg = '';

    const parsedSeed = String(this.seedInput ?? '').trim() === '' ? undefined : Number(String(this.seedInput).trim());
    this.gameStateService.startGame({
      playerName: this.playerName.trim() || 'Explorer',
      mazeId: this.selectedMazeId,
      level: this.selectedLevel,
      seed: Number.isFinite(parsedSeed) ? parsedSeed : undefined,
      ruleSet: this.depthsMode ? 'DEPTHS' : 'CLASSIC'
    }).subscribe({
      next: state => {
        this.starting = false;
        void this.router.navigate(['/game', state.gameId]);
      },
      error: err => {
        this.starting = false;
        this.errorMsg = err.error?.message || 'Failed to start game';
      }
    });
  }
}
