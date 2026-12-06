import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatSortModule, Sort } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Observable, debounceTime, of } from 'rxjs';
import { DEFAULT_PAGE_SIZE, PAGE_SIZE_OPTIONS } from '../../core/api/page';
import { Role, User } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { errorMessage } from '../../core/http/problem';
import { confirm } from '../../shared/confirm-dialog/confirm-dialog';
import { NotifyService } from '../../shared/notify.service';
import { UserAdminService, UserSearch } from './user-admin.service';

export const ROLES: { value: Role; label: string }[] = [
  { value: 'ADMIN', label: 'Admin' },
  { value: 'MANAGER', label: 'Manager' },
  { value: 'EMPLOYEE', label: 'Employee' },
];

/** Admin screen: find users, change their role, enable or disable their account. */
@Component({
  selector: 'app-user-admin',
  imports: [
    DatePipe,
    ReactiveFormsModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatPaginatorModule,
    MatProgressBarModule,
    MatSelectModule,
    MatSlideToggleModule,
    MatSortModule,
    MatTableModule,
    MatTooltipModule,
  ],
  templateUrl: './user-admin.html',
  styleUrl: './user-admin.scss',
})
export class UserAdmin {
  private readonly users = inject(UserAdminService);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(NotifyService);
  private readonly auth = inject(AuthService);

  protected readonly roles = ROLES;
  protected readonly columns = ['firstName', 'email', 'role', 'enabled', 'createdAt'];
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;

  protected readonly filters = new FormGroup({
    search: new FormControl('', { nonNullable: true }),
    role: new FormControl<Role | null>(null),
    enabled: new FormControl<boolean | null>(null),
  });

  protected readonly criteria = signal<UserSearch>({});
  protected readonly page = signal(0);
  protected readonly size = signal(DEFAULT_PAGE_SIZE);
  protected readonly sort = signal<Sort>({ active: 'createdAt', direction: 'desc' });
  /** Rows waiting for the server, so their controls are disabled meanwhile. */
  protected readonly busy = signal<ReadonlySet<number>>(new Set());

  protected readonly result = rxResource({
    params: () => ({
      criteria: this.criteria(),
      page: this.page(),
      size: this.size(),
      sort: this.sort(),
    }),
    stream: ({ params }) =>
      this.users.search(params.criteria, {
        page: params.page,
        size: params.size,
        sort: params.sort.direction ? `${params.sort.active},${params.sort.direction}` : undefined,
      }),
  });
  protected readonly loadError = computed(() =>
    this.result.error() ? errorMessage(this.result.error()) : null,
  );

  constructor() {
    this.filters.valueChanges.pipe(debounceTime(300), takeUntilDestroyed()).subscribe(() => {
      const value = this.filters.getRawValue();
      this.page.set(0);
      this.criteria.set({
        search: value.search.trim() || null,
        role: value.role,
        enabled: value.enabled,
      });
    });
  }

  /** The backend refuses changes to your own role or status (so an Admin cannot lock themselves out). */
  protected isSelf(user: User): boolean {
    return user.id === this.auth.user()?.id;
  }

  protected isBusy(user: User): boolean {
    return this.busy().has(user.id);
  }

  protected onSort(sort: Sort): void {
    this.page.set(0);
    this.sort.set(sort);
  }

  protected onPage(event: PageEvent): void {
    this.page.set(event.pageIndex);
    this.size.set(event.pageSize);
  }

  protected changeRole(user: User, role: Role): void {
    this.save(
      user,
      this.users.changeRole(user.id, role),
      `${user.firstName} is now ${roleLabel(role)}`,
    );
  }

  protected setEnabled(user: User, enabled: boolean): void {
    const confirmed$: Observable<boolean> = enabled
      ? of(true)
      : confirm(this.dialog, {
          title: 'Disable account',
          message: `${user.firstName} ${user.lastName} will not be able to sign in. A session already open ends when its token expires (within 60 minutes).`,
          confirmLabel: 'Disable',
        });
    confirmed$.subscribe((ok) => {
      if (ok) {
        this.save(
          user,
          this.users.setEnabled(user.id, enabled),
          `${user.firstName}'s account was ${enabled ? 'enabled' : 'disabled'}`,
        );
      } else {
        this.result.reload(); // put the toggle back
      }
    });
  }

  private save(user: User, request$: Observable<User>, message: string): void {
    this.setBusy(user.id, true);
    request$.subscribe({
      next: (updated) => {
        this.setBusy(user.id, false);
        this.result.update((page) =>
          page
            ? { ...page, content: page.content.map((u) => (u.id === updated.id ? updated : u)) }
            : page,
        );
        this.notify.success(message);
      },
      error: (error: unknown) => {
        this.setBusy(user.id, false);
        this.notify.error(error);
        this.result.reload(); // show the real values again
      },
    });
  }

  private setBusy(userId: number, busy: boolean): void {
    this.busy.update((current) => {
      const next = new Set(current);
      if (busy) {
        next.add(userId);
      } else {
        next.delete(userId);
      }
      return next;
    });
  }
}

export function roleLabel(role: Role): string {
  return ROLES.find((r) => r.value === role)?.label ?? role;
}
