import { HttpErrorResponse } from '@angular/common/http';
import { AbstractControl, FormGroup } from '@angular/forms';

/** The backend's RFC 7807 error body. */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  errors?: { field: string; message: string }[];
}

const OFFLINE = 'Cannot reach the server. Check that the backend is running.';
const FALLBACK = 'Something went wrong. Please try again.';

export function problemOf(error: unknown): ProblemDetail | null {
  if (error instanceof HttpErrorResponse && error.error && typeof error.error === 'object') {
    return error.error as ProblemDetail;
  }
  return null;
}

/** One sentence to show the user, taken from the server's answer when there is one. */
export function errorMessage(error: unknown, fallback = FALLBACK): string {
  if (error instanceof HttpErrorResponse && error.status === 0) {
    return OFFLINE;
  }
  const problem = problemOf(error);
  return problem?.detail ?? problem?.title ?? fallback;
}

/**
 * Puts the server's field errors on the matching form controls, under the key "server",
 * so they show next to the field like any other validation message.
 * Returns true if at least one field error was placed.
 */
export function applyFieldErrors(form: FormGroup, error: unknown): boolean {
  let applied = false;
  for (const fieldError of problemOf(error)?.errors ?? []) {
    const control: AbstractControl | null = form.get(fieldError.field);
    if (control) {
      control.setErrors({ ...control.errors, server: fieldError.message });
      control.markAsTouched();
      applied = true;
    }
  }
  return applied;
}
