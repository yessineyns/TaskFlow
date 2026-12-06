import { Component, computed, input } from '@angular/core';
import { outputFromObservable, toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { provideNativeDateAdapter } from '@angular/material/core';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { debounceTime, distinctUntilChanged, filter, map } from 'rxjs';
import { toIsoDate } from '../../../shared/dates';
import { Member } from '../../projects/project.models';
import { PRIORITIES, STATUSES, TaskFilter, TaskPriority, TaskStatus } from '../task.models';

/** How long to wait after the last change before searching, so typing does not fire a request per key. */
export const FILTER_DEBOUNCE_MS = 300;

const dueRangeValid = (group: AbstractControl): ValidationErrors | null => {
  const from = group.get('dueFrom')?.value as Date | null;
  const to = group.get('dueTo')?.value as Date | null;
  return from && to && from > to ? { dueRange: true } : null;
};

/**
 * The task list's filter bar. Emits a clean TaskFilter (only the filters that are set) after a
 * short pause, and never while the date range is backwards.
 */
@Component({
  selector: 'app-task-filters',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatCheckboxModule,
    MatDatepickerModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
  ],
  providers: [provideNativeDateAdapter()],
  templateUrl: './task-filters.html',
  styleUrl: './task-filters.scss',
})
export class TaskFilters {
  readonly members = input<Member[]>([]);
  /** The board has its own status columns and does not filter by date, so it shows fewer fields. */
  readonly mode = input<'list' | 'board'>('list');

  protected readonly statuses = STATUSES;
  protected readonly priorities = PRIORITIES;

  protected readonly form = new FormGroup(
    {
      search: new FormControl('', { nonNullable: true }),
      status: new FormControl<TaskStatus | null>(null),
      priority: new FormControl<TaskPriority | null>(null),
      assigneeId: new FormControl<number | null>(null),
      dueFrom: new FormControl<Date | null>(null),
      dueTo: new FormControl<Date | null>(null),
      overdue: new FormControl(false, { nonNullable: true }),
    },
    { validators: dueRangeValid },
  );

  private readonly filter$ = this.form.valueChanges.pipe(
    debounceTime(FILTER_DEBOUNCE_MS),
    filter(() => this.form.valid),
    map(() => toFilter(this.form.getRawValue())),
    distinctUntilChanged((a, b) => JSON.stringify(a) === JSON.stringify(b)),
  );

  /** The current filters, emitted when they change. */
  readonly filterChange = outputFromObservable(this.filter$);

  private readonly current = toSignal(this.filter$, { initialValue: {} as TaskFilter });
  protected readonly active = computed(() => Object.keys(this.current()).length > 0);

  protected clear(): void {
    this.form.reset();
  }
}

/** Drops empty values so the request only carries real filters. */
export function toFilter(value: {
  search: string;
  status: TaskStatus | null;
  priority: TaskPriority | null;
  assigneeId: number | null;
  dueFrom: Date | null;
  dueTo: Date | null;
  overdue: boolean;
}): TaskFilter {
  const result: TaskFilter = {};
  const search = value.search.trim();
  if (search) result.search = search;
  if (value.status) result.status = value.status;
  if (value.priority) result.priority = value.priority;
  if (value.assigneeId !== null) result.assigneeId = value.assigneeId;
  if (value.dueFrom) result.dueFrom = toIsoDate(value.dueFrom);
  if (value.dueTo) result.dueTo = toIsoDate(value.dueTo);
  if (value.overdue) result.overdue = true;
  return result;
}
