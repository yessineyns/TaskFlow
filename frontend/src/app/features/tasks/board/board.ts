import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import {
  CdkDrag,
  CdkDragDrop,
  CdkDragPlaceholder,
  CdkDropList,
  CdkDropListGroup,
} from '@angular/cdk/drag-drop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { AuthService } from '../../../core/auth/auth.service';
import { errorMessage } from '../../../core/http/problem';
import { NotifyService } from '../../../shared/notify.service';
import { canMoveTask } from '../../projects/permissions';
import { Member, Project } from '../../projects/project.models';
import { TaskFilters } from '../task-filters/task-filters';
import { TaskFormData, TaskFormDialog, TaskFormResult } from '../task-form-dialog/task-form-dialog';
import { STATUSES, Task, TaskFilter, TaskStatus, priorityLabel } from '../task.models';
import { TaskService } from '../task.service';
import { Columns, emptyColumns, findTask, moveTask, replaceTask, toColumns } from './board-state';

/**
 * The Kanban board. Dragging a card moves it at once (optimistic update) and then asks the
 * server. If the server refuses, the card goes back where it was; on a 409 the board reloads
 * so you see what the other person did.
 */
@Component({
  selector: 'app-board',
  imports: [
    DatePipe,
    CdkDropListGroup,
    CdkDropList,
    CdkDrag,
    CdkDragPlaceholder,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatProgressBarModule,
    MatTooltipModule,
    TaskFilters,
  ],
  templateUrl: './board.html',
  styleUrl: './board.scss',
})
export class Board {
  private readonly taskService = inject(TaskService);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(NotifyService);
  private readonly auth = inject(AuthService);

  readonly project = input.required<Project>();
  readonly members = input<Member[]>([]);

  protected readonly statuses = STATUSES;
  protected readonly priorityLabel = priorityLabel;
  protected readonly filter = signal<TaskFilter>({});

  private readonly board = rxResource({
    params: () => ({ projectId: this.project().id, filter: this.filter() }),
    stream: ({ params }) => this.taskService.board(params.projectId, params.filter),
  });

  /** What the screen shows. Starts from the server's board and changes locally while dragging. */
  protected readonly columns = signal<Columns>(emptyColumns());
  /** Cards waiting for the server's answer to a move. */
  protected readonly saving = signal<ReadonlySet<number>>(new Set());

  protected readonly loading = this.board.isLoading;
  protected readonly loadError = computed(() =>
    this.board.error() ? errorMessage(this.board.error()) : null,
  );

  constructor() {
    effect(() => {
      if (this.board.hasValue()) {
        this.columns.set(toColumns(this.board.value().columns));
      }
    });
  }

  reload(): void {
    this.board.reload();
  }

  protected canMove(task: Task): boolean {
    return canMoveTask(this.auth.user(), this.project(), task);
  }

  protected isSaving(task: Task): boolean {
    return this.saving().has(task.id);
  }

  protected onDrop(event: CdkDragDrop<TaskStatus, TaskStatus, Task>): void {
    if (event.previousContainer !== event.container) {
      this.move(event.item.data, event.container.data);
    }
    // Reordering inside a column is not saved: cards are always sorted by priority and due date.
  }

  /** Used by drag and drop and by the card's "Move to" menu (keyboard and touch friendly). */
  move(task: Task, to: TaskStatus): void {
    if (task.status === to || this.isSaving(task) || !this.canMove(task)) {
      return;
    }
    const before = this.columns();
    this.columns.set(moveTask(before, task.id, to));
    this.setSaving(task.id, true);

    this.taskService.changeStatus(task.id, to, task.version).subscribe({
      next: (updated) => {
        this.setSaving(task.id, false);
        this.columns.update((columns) => replaceTask(columns, updated));
      },
      error: (error: unknown) => {
        this.setSaving(task.id, false);
        this.columns.set(rollback(this.columns(), before, task));
        this.notify.error(error);
        if (error instanceof HttpErrorResponse && error.status === 409) {
          this.reload();
        }
      },
    });
  }

  protected onFilter(filter: TaskFilter): void {
    this.filter.set(filter);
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

  private setSaving(taskId: number, saving: boolean): void {
    this.saving.update((current) => {
      const next = new Set(current);
      if (saving) {
        next.add(taskId);
      } else {
        next.delete(taskId);
      }
      return next;
    });
  }
}

/**
 * Puts one card back where it was before a failed move, keeping any other moves that
 * finished in the meantime.
 */
function rollback(current: Columns, before: Columns, task: Task): Columns {
  const original = findTask(before, task.id);
  return original ? replaceTask(current, original) : current;
}
