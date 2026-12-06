import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, numberAttribute, viewChild } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTabsModule } from '@angular/material/tabs';
import { Router, RouterLink } from '@angular/router';
import { filter, switchMap } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { errorMessage } from '../../../core/http/problem';
import { confirm } from '../../../shared/confirm-dialog/confirm-dialog';
import { NotifyService } from '../../../shared/notify.service';
import { ProjectStats } from '../../dashboard/project-stats/project-stats';
import { Board } from '../../tasks/board/board';
import { TaskList } from '../../tasks/task-list/task-list';
import { MembersPanel } from '../members-panel/members-panel';
import { canManageProject } from '../permissions';
import { Project } from '../project.models';
import { ProjectService } from '../project.service';
import { ProjectFormDialog } from '../project-form-dialog/project-form-dialog';

/** One project: header with owner actions, then Board, List, Stats and Members tabs. */
@Component({
  selector: 'app-project-detail',
  imports: [
    DatePipe,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressBarModule,
    MatTabsModule,
    Board,
    MembersPanel,
    ProjectStats,
    TaskList,
  ],
  templateUrl: './project-detail.html',
  styleUrl: './project-detail.scss',
})
export class ProjectDetail {
  private readonly projectService = inject(ProjectService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly notify = inject(NotifyService);
  private readonly auth = inject(AuthService);

  private readonly taskList = viewChild(TaskList);
  private readonly board = viewChild(Board);

  /** From the URL, bound by the router. */
  readonly projectId = input.required({ transform: numberAttribute });

  protected readonly project = rxResource({
    params: () => this.projectId(),
    stream: ({ params }) => this.projectService.get(params),
  });
  protected readonly members = rxResource({
    params: () => this.projectId(),
    stream: ({ params }) => this.projectService.members(params),
  });

  protected readonly canManage = computed(
    () => this.project.hasValue() && canManageProject(this.auth.user(), this.project.value()),
  );
  protected readonly notFound = computed(() => {
    const error = this.project.error();
    return error instanceof HttpErrorResponse && error.status === 404;
  });
  protected readonly loadError = computed(() =>
    this.project.error() ? errorMessage(this.project.error()) : null,
  );

  protected edit(project: Project): void {
    this.dialog
      .open<ProjectFormDialog, Project, Project>(ProjectFormDialog, {
        width: '520px',
        data: project,
      })
      .afterClosed()
      .subscribe((saved) => {
        if (saved) {
          this.project.set(saved);
          this.notify.success('Project saved');
        }
      });
  }

  protected delete(project: Project): void {
    confirm(this.dialog, {
      title: 'Delete project',
      message: `Delete "${project.name}" and all of its tasks? This cannot be undone.`,
      confirmLabel: 'Delete project',
    })
      .pipe(
        filter(Boolean),
        switchMap(() => this.projectService.delete(project.id)),
      )
      .subscribe({
        next: () => {
          this.notify.success(`"${project.name}" was deleted`);
          void this.router.navigate(['/projects']);
        },
        error: (error: unknown) => this.notify.error(error),
      });
  }

  /** Adding or removing someone changes the member count, and removal unassigns tasks. */
  protected onMembersChanged(): void {
    this.members.reload();
    this.project.reload();
    // Only rendered while its tab is open; otherwise it loads fresh when the tab is opened.
    this.taskList()?.reload();
    this.board()?.reload();
  }
}
