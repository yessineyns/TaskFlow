import { DatePipe } from '@angular/common';
import { Component, computed, inject, linkedSignal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { errorMessage } from '../../core/http/problem';
import { ProjectService } from '../projects/project.service';
import { statusLabel } from '../tasks/task.models';
import { DashboardService } from './dashboard.service';
import { ProjectStats } from './project-stats/project-stats';
import { StatTile } from './stat-tile/stat-tile';

export const MY_TASKS_LIMIT = 8;

/** Landing page: my numbers, my next tasks, platform totals for Admins, and one project's statistics. */
@Component({
  selector: 'app-dashboard',
  imports: [
    DatePipe,
    RouterLink,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatProgressBarModule,
    MatSelectModule,
    ProjectStats,
    StatTile,
  ],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard {
  private readonly dashboardService = inject(DashboardService);
  private readonly projectService = inject(ProjectService);
  protected readonly auth = inject(AuthService);
  protected readonly statusLabel = statusLabel;

  protected readonly summary = rxResource({ stream: () => this.dashboardService.dashboard() });
  protected readonly myTasks = rxResource({
    stream: () => this.dashboardService.myOpenTasks(MY_TASKS_LIMIT),
  });
  protected readonly projects = rxResource({
    stream: () => this.projectService.list('', { page: 0, size: 100, sort: 'name,asc' }),
  });

  /** The project whose statistics are shown: the first one until the user picks another. */
  protected readonly selectedProjectId = linkedSignal<number | null>(() =>
    this.projects.hasValue() ? (this.projects.value().content[0]?.id ?? null) : null,
  );

  protected readonly summaryError = computed(() =>
    this.summary.error() ? errorMessage(this.summary.error()) : null,
  );
}
