import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSortModule, Sort } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { DEFAULT_PAGE_SIZE, PAGE_SIZE_OPTIONS } from '../../../core/api/page';
import { AuthService } from '../../../core/auth/auth.service';
import { errorMessage } from '../../../core/http/problem';
import { NotifyService } from '../../../shared/notify.service';
import { canMoveTask } from '../../projects/permissions';
import { Member, Project } from '../../projects/project.models';
import { TaskFilters } from '../task-filters/task-filters';
import { TaskFormData, TaskFormDialog, TaskFormResult } from '../task-form-dialog/task-form-dialog';
import { STATUSES, Task, TaskFilter, TaskStatus, priorityLabel } from '../task.models';
import { TaskService } from '../task.service';

/** A project's tasks: filters, a sortable table, paging, quick status change, and the task form. */
@Component({
  selector: 'app-task-list',
  imports: [
    DatePipe,
    MatButtonModule,
    MatIconModule,
    MatPaginatorModule,
    MatProgressBarModule,
    MatSelectModule,
    MatSortModule,
    MatTableModule,
    MatTooltipModule,
    TaskFilters,
  ],
  templateUrl: './task-list.html',
  styleUrl: './task-list.scss',
})
export class TaskList {
  private readonly taskService = inject(TaskService);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(NotifyService);
  private readonly auth = inject(AuthService);

  readonly project = input.required<Project>();
  readonly members = input<Member[]>([]);

  protected readonly columns = ['title', 'status', 'priority', 'assignee', 'dueDate', 'createdAt'];
  protected readonly statuses = STATUSES;
  protected readonly priorityLabel = priorityLabel;
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;

  protected readonly filter = signal<TaskFilter>({});
  protected readonly page = signal(0);
  protected readonly size = signal(DEFAULT_PAGE_SIZE);
  protected readonly sort = signal<Sort>({ active: 'createdAt', direction: 'desc' });

  protected readonly tasks = rxResource({
    params: () => ({
      projectId: this.project().id,
      filter: this.filter(),
      page: this.page(),
      size: this.size(),
      sort: this.sort(),
    }),
    stream: ({ params }) =>
      this.taskService.search(params.projectId, params.filter, {
        page: params.page,
        size: params.size,
        sort: params.sort.direction ? `${params.sort.active},${params.sort.direction}` : undefined,
      }),
  });
  protected readonly loadError = computed(() =>
    this.tasks.error() ? errorMessage(this.tasks.error()) : null,
  );

  reload(): void {
    this.tasks.reload();
  }

  protected onFilter(filter: TaskFilter): void {
    this.page.set(0);
    this.filter.set(filter);
  }

  protected onSort(sort: Sort): void {
    this.page.set(0);
    this.sort.set(sort);
  }

  protected onPage(event: PageEvent): void {
    this.page.set(event.pageIndex);
    this.size.set(event.pageSize);
  }

  protected canMove(task: Task): boolean {
    return canMoveTask(this.auth.user(), this.project(), task);
  }

  /** Quick move from the table. Replaces the row with the server's answer, which has the new version. */
  protected changeStatus(task: Task, status: TaskStatus): void {
    this.taskService.changeStatus(task.id, status, task.version).subscribe({
      next: (updated) =>
        this.tasks.update((page) =>
          page
            ? { ...page, content: page.content.map((t) => (t.id === updated.id ? updated : t)) }
            : page,
        ),
      error: (error: unknown) => {
        this.notify.error(error);
        // Put the row back as the server has it (on a 409, that is someone else's newer version).
        this.reload();
      },
    });
  }

  protected openNew(): void {
    this.openForm({ project: this.project(), members: this.members() });
  }

  protected open(task: Task): void {
    this.openForm({ project: this.project(), members: this.members(), task });
  }

  private openForm(data: TaskFormData): void {
    this.dialog
      .open<TaskFormDialog, TaskFormData, TaskFormResult>(TaskFormDialog, { width: '600px', data })
      .afterClosed()
      .subscribe((result) => {
        if (result) {
          this.notify.success(
            result === 'deleted' ? 'Task deleted' : data.task ? 'Task saved' : 'Task created',
          );
          this.reload();
        }
      });
  }
}
