import { Component, input } from '@angular/core';
import { MatCardModule } from '@angular/material/card';

/** Stands in for pages that later milestones build. Heading and milestone come from route data. */
@Component({
  selector: 'app-placeholder',
  imports: [MatCardModule],
  template: `
    <h1>{{ heading() }}</h1>
    <mat-card appearance="outlined">
      <mat-card-content>This page is built in Milestone {{ milestone() }}.</mat-card-content>
    </mat-card>
  `,
})
export class Placeholder {
  readonly heading = input('');
  readonly milestone = input<number>();
}
