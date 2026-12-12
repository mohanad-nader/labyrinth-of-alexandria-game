import { Routes } from '@angular/router';
import { MainMenuComponent } from './components/main-menu/main-menu.component';
import { GameBoardComponent } from './components/game-board/game-board.component';
import { CutsceneComponent } from './components/cutscene/cutscene.component';
import { introGuard } from './services/story.service';

export const routes: Routes = [
  { path: '', component: MainMenuComponent },
  // First run: the guard sends the player through the cutscene once, then back here. ?intro=skip bypasses it.
  { path: 'game/:id', component: GameBoardComponent, canActivate: [introGuard] },
  { path: 'story/intro', component: CutsceneComponent },
  { path: '**', redirectTo: '' }
];
