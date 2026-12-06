import { Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { errorMessage } from '../../../core/http/problem';
import { PRIORITIES, STATUSES } from '../../tasks/task.models';
import { DashboardService } from '../dashboard.service';
import { StatTile } from '../stat-tile/stat-tile';

/** Share of a whole, in percent, for bar widths. Zero when there is nothing to divide. */
export function percentOf(part: number, whole: number): number {
  return whole > 0 ? (part / whole) * 100 : 0;
}

/**
 * One project's numbers: headline tiles, status split, priority bars and member workload.
 * Plain HTML bars: every value is also written as text, so nothing depends on color or hover.
 */
@Component({
  selector: 'app-project-stats',
  imports: [MatIconModule, MatProgressBarModule, MatTooltipModule, StatTile],
  templateUrl: './project-stats.html',
  styleUrl: './project-stats.scss',
})
export class ProjectStats {
  private readonly dashboardService = inject(DashboardService);

  readonly projectId = input.required<number>();

  protected readonly statuses = STATUSES;
  protected readonly priorities = PRIORITIES;
  protected readonly percentOf = percentOf;

  protected readonly stats = rxResource({
    params: () => this.projectId(),
    stream: ({ params }) => this.dashboardService.projectStats(params),
  });
  protected readonly loadError = computed(() =>
    this.stats.error() ? errorMessage(this.stats.error()) : null,
  );

  /** Longest priority bar = the biggest priority count. */
  protected readonly maxPriority = computed(() =>
    this.stats.hasValue() ? Math.max(...Object.values(this.stats.value().byPriority)) : 0,
  );
  /** Longest workload bar = the busiest member. */
  protected readonly maxOpen = computed(() =>
    this.stats.hasValue() ? Math.max(0, ...this.stats.value().workload.map((w) => w.open)) : 0,
  );

  reload(): void {
    this.stats.reload();
  }
}
