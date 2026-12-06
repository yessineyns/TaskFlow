import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterOutlet } from '@angular/router';
import { HealthService } from './core/health/health.service';

/**
 * Root shell. For Milestone 0 it only shows whether the backend is reachable;
 * the real layout and navigation arrive in Milestone 6.
 */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  private readonly health = inject(HealthService);

  protected readonly backendStatus = toSignal(this.health.checkBackend());
}
