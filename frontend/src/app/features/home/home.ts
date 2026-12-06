import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';

/** Landing page after sign-in. The real dashboard with charts replaces this in Milestone 9. */
@Component({
  selector: 'app-home',
  imports: [MatCardModule, MatButtonModule, RouterLink],
  template: `
    @if (auth.user(); as user) {
      <h1>Welcome, {{ user.firstName }}</h1>
      <mat-card appearance="outlined">
        <mat-card-content>
          <p>
            You are signed in as <strong>{{ user.email }}</strong> with the role
            <span class="role-badge" [attr.data-role]="user.role">{{ user.role }}</span>.
          </p>
          <p>Your dashboard with task statistics arrives in Milestone 9.</p>
        </mat-card-content>
        <mat-card-actions>
          <a mat-button routerLink="/projects">Go to projects</a>
        </mat-card-actions>
      </mat-card>
    }
  `,
})
export class Home {
  protected readonly auth = inject(AuthService);
}
