import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { errorMessage } from '../core/http/problem';

/** Short messages at the bottom of the screen after an action. */
@Injectable({ providedIn: 'root' })
export class NotifyService {
  private readonly snackBar = inject(MatSnackBar);

  success(message: string): void {
    this.snackBar.open(message, undefined, { duration: 3000 });
  }

  error(error: unknown, fallback?: string): void {
    this.snackBar.open(errorMessage(error, fallback), 'Close', {
      duration: 6000,
      panelClass: 'snack-error',
    });
  }
}
