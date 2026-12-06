import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { debounceTime, distinctUntilChanged, map } from 'rxjs';
import { DEFAULT_PAGE_SIZE, PAGE_SIZE_OPTIONS } from '../../../core/api/page';
import { AuthService } from '../../../core/auth/auth.service';
import { errorMessage } from '../../../core/http/problem';
import { Project } from '../project.models';
import { ProjectService } from '../project.service';
import { ProjectFormDialog } from '../project-form-dialog/project-form-dialog';

/** Projects I belong to (all of them for Admins), with search, sorting and paging. */
@Component({
  selector: 'app-project-list',
  imports: [
    DatePipe,
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatPaginatorModule,
    MatProgressBarModule,
    MatSelectModule,
  ],
  templateUrl: './project-list.html',
  styleUrl: './project-list.scss',
})
export class ProjectList {
  private readonly projectService = inject(ProjectService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthService);

  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;
  protected readonly searchControl = new FormControl('', { nonNullable: true });
  protected readonly sortControl = new FormControl('createdAt,desc', { nonNullable: true });

  private readonly search = signal('');
  private readonly sort = signal('createdAt,desc');
  protected readonly page = signal(0);
  protected readonly size = signal(DEFAULT_PAGE_SIZE);

  protected readonly canCreate = computed(() => this.auth.hasRole('ADMIN', 'MANAGER'));

  protected readonly projects = rxResource({
    params: () => ({
      search: this.search(),
      page: this.page(),
      size: this.size(),
      sort: this.sort(),
    }),
    stream: ({ params }) =>
      this.projectService.list(params.search, {
        page: params.page,
        size: params.size,
        sort: params.sort,
      }),
  });
  protected readonly loadError = computed(() =>
    this.projects.error() ? errorMessage(this.projects.error()) : null,
  );

  constructor() {
    // Wait for a pause in typing before searching, and start again from the first page.
    this.searchControl.valueChanges
      .pipe(
        map((value) => value.trim()),
        debounceTime(300),
        distinctUntilChanged(),
        takeUntilDestroyed(),
      )
      .subscribe((value) => {
        this.page.set(0);
        this.search.set(value);
      });
    this.sortControl.valueChanges.pipe(takeUntilDestroyed()).subscribe((value) => {
      this.page.set(0);
      this.sort.set(value);
    });
  }

  protected onPage(event: PageEvent): void {
    this.page.set(event.pageIndex);
    this.size.set(event.pageSize);
  }

  protected create(): void {
    this.dialog
      .open<ProjectFormDialog, null, Project>(ProjectFormDialog, { width: '520px', data: null })
      .afterClosed()
      .subscribe((created) => {
        if (created) {
          void this.router.navigate(['/projects', created.id]);
        }
      });
  }
}
