import { Component, Input, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { GameState } from '../../models/game-state.model';
import { markStageCleared, nextStageAfter, StageMeta } from '../../data/campaign';
import { GameStateService } from '../../services/game-state.service';
import { EPILOGUE_VERSION, StoryService } from '../../services/story.service';

const FALLBACK_EPILOGUE = ['In 1900, a donkey fell through a hole in the ground', 'and found all of this again.'];

@Component({
  selector: 'app-game-over',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './game-over.component.html',
  styleUrl: './game-over.component.scss'
})
export class GameOverComponent implements OnInit {
  @Input({ required: true }) state!: GameState;
  epilogue: string[] | null = null;
  nextStage: StageMeta | undefined;
  advancing = false;

  constructor(private gameStateService: GameStateService, private router: Router, private story: StoryService) {}

  get isWin(): boolean {
    return this.state.status === 'WON';
  }

  /** The donkey epilogue shows once, after the first win ever on this browser. */
  ngOnInit(): void {
    if (this.isWin) {
      markStageCleared(this.state.maze.id);
      this.nextStage = nextStageAfter(this.state.maze.id);
      if (!this.story.hasSeen('epilogue', EPILOGUE_VERSION)) {
        this.story.markSeen('epilogue', EPILOGUE_VERSION);
        this.epilogue = FALLBACK_EPILOGUE;
        this.story.loadScript('intro').then(s => { if (s.epilogue_after_first_win?.text?.length) this.epilogue = s.epilogue_after_first_win.text; }).catch(() => undefined);
      }
    }
  }

  playNextStage(): void {
    if (!this.nextStage || this.advancing) return;
    this.advancing = true;
    this.gameStateService.startGame({
      playerName: this.state.playerName,
      mazeId: this.nextStage.mazeId,
      level: this.state.level,
      ruleSet: this.state.ruleSet
    }).subscribe({
      next: next => {
        this.advancing = false;
        void this.router.navigate(['/game', next.gameId]);
      },
      error: () => { this.advancing = false; }
    });
  }

  restart(): void { this.gameStateService.restart(); }
  backToMenu(): void { void this.router.navigate(['/']); }
}
