import { Component, HostBinding, Input } from '@angular/core';

@Component({
  selector: 'app-compass',
  standalone: true,
  templateUrl: './compass.component.html',
  styleUrl: './compass.component.scss'
})
export class CompassComponent {
  @Input() bearing = 0;
  @Input() directionLabel = 'N';
  /** Small corner variant used by the in-screen HUD. */
  @Input() @HostBinding('class.compact') compact = false;
}
