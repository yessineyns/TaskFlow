import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import {
  MAT_DIALOG_DATA,
  MatDialog,
  MatDialogModule,
  MatDialogRef,
} from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Observable, concatMap, filter, of, switchMap } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { applyFieldErrors, errorMessage } from '../../../core/http/problem';
import { confirm } from '../../../shared/confirm-dialog/confirm-dialog';
import { fromIsoDate, toIsoDate, today } from '../../../shared/dates';
import { canAssignTask, canEditTask, canMoveTask } from '../../projects/permissions';
import { Member, Project } from '../../projects/project.models';
import { PRIORITIES, STATUSES, Task, TaskPriority, TaskStatus } from '../task.models';
import { TaskService } from '../task.service';

export interface TaskFormData {
  project: Project;
  members: Member[];
  /** Absent when creating a task. */
  task?: Task;
}

export type TaskFormResult = 'saved' | 'deleted';

/**
 * Create a task, or view and edit one. Each field is only editable by the people the backend
 * allows: details by the reporter, owner or Admin; status also by the assignee; assignee only
 * by the owner or Admin.
 */
@Component({
  selector: 'app-task-form-dialog',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatDatepickerModule,
    MatDialogModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
  ],
  providers: [provideNativeDateAdapter()],
  templateUrl: './task-form-dialog.html',
  styleUrl: './task-form-dialog.scss',
})
export class TaskFormDialog {
  private readonly taskService = inject(TaskService);
  private readonly dialog = inject(MatDialog);
  private readonly dialogRef = inject<MatDialogRef<TaskFormDialog, TaskFormResult>>(MatDialogRef);
  protected readonly data = inject<TaskFormData>(MAT_DIALOG_DATA);
  private readonly user = inject(AuthService).user();

  protected readonly task = this.data.task ?? null;
  protected readonly statuses = STATUSES;
  protected readonly priorities = PRIORITIES;
  /** A new task cannot be due in the past; an existing one can, so overdue tasks stay editable. */
  protected readonly minDueDate = this.task ? null : today();

  protected readonly canEdit = !this.task || canEditTask(this.user, this.data.project, this.task);
  protected readonly canMove = !!this.task && canMoveTask(this.user, this.data.project, this.task);
  /** Anyone creating a task may pick an assignee; changing it later is for the owner or an Admin. */
  protected readonly canAssign = !this.task || canAssignTask(this.user, this.data.project);
  protected readonly readOnly = !this.canEdit && !this.canMove && !this.canAssign;

  protected readonly form = new FormGroup({
    title: new FormControl(this.task?.title ?? '', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(200)],
    }),
    description: new FormControl(this.task?.description ?? '', {
      nonNullable: true,
      validators: Validators.maxLength(5000),
    }),
    priority: new FormControl<TaskPriority>(this.task?.priority ?? 'MEDIUM', { nonNullable: true }),
    dueDate: new FormControl<Date | null>(fromIsoDate(this.task?.dueDate)),
    status: new FormControl<TaskStatus>(this.task?.status ?? 'TODO', { nonNullable: true }),
    assigneeId: new FormControl<number | null>(this.task?.assignee?.id ?? null),
  });

  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    if (!this.canEdit) {
      this.form.controls.title.disable();
      this.form.controls.description.disable();
      this.form.controls.priority.disable();
      this.form.controls.dueDate.disable();
    }
    if (!this.canMove) {
      this.form.controls.status.disable();
    }
    if (!this.canAssign) {
      this.form.controls.assigneeId.disable();
    }
  }

  protected save(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    const request$ = this.task ? this.saveChanges(this.task) : this.createTask();
    request$.subscribe({
      next: () => this.dialogRef.close('saved'),
      error: (error: unknown) => {
        this.saving.set(false);
        if (error instanceof HttpErrorResponse && error.status === 409) {
          this.error.set(
            errorMessage(error) +
              ' Close this form and open the task again to see the latest version.',
          );
        } else if (!applyFieldErrors(this.form, error)) {
          this.error.set(errorMessage(error));
        }
      },
    });
  }

  protected delete(): void {
    const task = this.task!;
    confirm(this.dialog, {
      title: 'Delete task',
      message: `Delete "${task.title}"? This cannot be undone.`,
      confirmLabel: 'Delete task',
    })
      .pipe(
        filter(Boolean),
        switchMap(() => this.taskService.delete(task.id)),
      )
      .subscribe({
        next: () => this.dialogRef.close('deleted'),
        error: (error: unknown) => this.error.set(errorMessage(error)),
      });
  }

  private createTask(): Observable<Task> {
    const value = this.form.getRawValue();
    return this.taskService.create(this.data.project.id, {
      title: value.title.trim(),
      description: value.description.trim() || null,
      priority: value.priority,
      dueDate: toIsoDate(value.dueDate),
      assigneeId: value.assigneeId,
    });
  }

  /**
   * Details, status and assignee are separate endpoints with separate permissions. Send only
   * what changed, one after the other, each with the version returned by the previous call.
   */
  private saveChanges(original: Task): Observable<Task> {
    const value = this.form.getRawValue();
    const details = {
      title: value.title.trim(),
      description: value.description.trim() || null,
      priority: value.priority,
      dueDate: toIsoDate(value.dueDate),
    };
    const detailsChanged =
      details.title !== original.title ||
      details.description !== (original.description || null) ||
      details.priority !== original.priority ||
      details.dueDate !== original.dueDate;

    let result$: Observable<Task> = of(original);
    if (this.canEdit && detailsChanged) {
      result$ = result$.pipe(
        concatMap((task) =>
          this.taskService.update(task.id, { ...details, version: task.version }),
        ),
      );
    }
    if (this.canMove && value.status !== original.status) {
      result$ = result$.pipe(
        concatMap((task) => this.taskService.changeStatus(task.id, value.status, task.version)),
      );
    }
    if (this.canAssign && value.assigneeId !== (original.assignee?.id ?? null)) {
      result$ = result$.pipe(
        concatMap((task) => this.taskService.assign(task.id, value.assigneeId)),
      );
    }
    return result$;
  }
}
