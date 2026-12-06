import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Observable } from 'rxjs';
import { applyFieldErrors, errorMessage } from '../../../core/http/problem';
import { Project, ProjectRequest } from '../project.models';
import { ProjectService } from '../project.service';

/** Create a project (no data) or edit one (the project passed in). Closes with the saved project. */
@Component({
  selector: 'app-project-form-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
  ],
  template: `
    <h2 mat-dialog-title>{{ project ? 'Edit project' : 'New project' }}</h2>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <mat-dialog-content>
        @if (error(); as message) {
          <p class="banner error" role="alert">{{ message }}</p>
        }
        <mat-form-field appearance="outline" class="full">
          <mat-label>Name</mat-label>
          <input matInput formControlName="name" maxlength="120" required cdkFocusInitial />
          @if (form.controls.name.hasError('required')) {
            <mat-error>Name is required</mat-error>
          } @else if (form.controls.name.hasError('server')) {
            <mat-error>{{ form.controls.name.getError('server') }}</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline" class="full">
          <mat-label>Description</mat-label>
          <textarea matInput formControlName="description" rows="4" maxlength="2000"></textarea>
        </mat-form-field>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancel</button>
        <button mat-flat-button type="submit" [disabled]="saving()">
          {{ project ? 'Save' : 'Create project' }}
        </button>
      </mat-dialog-actions>
    </form>
  `,
})
export class ProjectFormDialog {
  private readonly projects = inject(ProjectService);
  private readonly dialogRef = inject<MatDialogRef<ProjectFormDialog, Project>>(MatDialogRef);
  protected readonly project = inject<Project | null>(MAT_DIALOG_DATA, { optional: true });

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: [this.project?.name ?? '', [Validators.required, Validators.maxLength(120)]],
    description: [this.project?.description ?? '', Validators.maxLength(2000)],
  });
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected save(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const request: ProjectRequest = {
      name: value.name.trim(),
      description: value.description.trim() || null,
    };
    const call: Observable<Project> = this.project
      ? this.projects.update(this.project.id, request)
      : this.projects.create(request);

    this.saving.set(true);
    this.error.set(null);
    call.subscribe({
      next: (saved) => this.dialogRef.close(saved),
      error: (error: unknown) => {
        this.saving.set(false);
        if (!applyFieldErrors(this.form, error)) {
          this.error.set(errorMessage(error));
        }
      },
    });
  }
}
