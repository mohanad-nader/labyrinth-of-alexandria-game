import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-compass',
  standalone: true,
  templateUrl: './compass.component.html',
  styleUrl: './compass.component.scss'
})
export class CompassComponent {
  @Input() bearing = 0;
  @Input() directionLabel = 'N';
}
