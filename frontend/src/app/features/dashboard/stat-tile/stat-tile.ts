import { Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

/** One headline number with its label. A number this important needs no chart. */
@Component({
  selector: 'app-stat-tile',
  imports: [MatIconModule],
  template: `
    <div class="tile" [class.alert]="alert() && value() > 0">
      <span class="label">
        @if (icon(); as name) {
          <mat-icon inline aria-hidden="true">{{ name }}</mat-icon>
        }
        {{ label() }}
      </span>
      <strong class="value">{{ value() }}</strong>
      @if (hint(); as text) {
        <span class="hint">{{ text }}</span>
      }
    </div>
  `,
  styles: `
    .tile {
      display: flex;
      flex-direction: column;
      gap: 4px;
      height: 100%;
      box-sizing: border-box;
      padding: 16px;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 12px;
      background: var(--mat-sys-surface);
    }
    .label {
      display: flex;
      align-items: center;
      gap: 6px;
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-label-large);
    }
    .value {
      font: var(--mat-sys-display-small);
      font-weight: 500;
      line-height: 1.1;
    }
    .hint {
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-body-small);
    }
    .alert {
      border-color: var(--mat-sys-error);
    }
    .alert .label {
      color: var(--mat-sys-error);
    }
  `,
})
export class StatTile {
  readonly label = input.required<string>();
  readonly value = input.required<number>();
  readonly icon = input<string>();
  readonly hint = input<string>();
  /** Shows a red outline and icon when the value is above zero (for overdue counts). */
  readonly alert = input(false);
}
