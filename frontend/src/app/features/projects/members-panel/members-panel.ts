import { DatePipe } from '@angular/common';
import { Component, inject, input, output, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatListModule } from '@angular/material/list';
import { MatTooltipModule } from '@angular/material/tooltip';
import { filter, switchMap } from 'rxjs';
import { errorMessage } from '../../../core/http/problem';
import { confirm } from '../../../shared/confirm-dialog/confirm-dialog';
import { NotifyService } from '../../../shared/notify.service';
import { Member } from '../project.models';
import { ProjectService } from '../project.service';

/** Who is in the project. The owner (or an Admin) can add people by email and remove them. */
@Component({
  selector: 'app-members-panel',
  imports: [
    DatePipe,
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatListModule,
    MatTooltipModule,
  ],
  templateUrl: './members-panel.html',
  styleUrl: './members-panel.scss',
})
export class MembersPanel {
  private readonly projectService = inject(ProjectService);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(NotifyService);

  readonly projectId = input.required<number>();
  readonly members = input.required<Member[]>();
  readonly canManage = input(false);
  /** Emitted after someone is added or removed, so the page can reload members and tasks. */
  readonly changed = output<void>();

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
  });
  protected readonly adding = signal(false);
  protected readonly addError = signal<string | null>(null);

  protected add(): void {
    if (this.form.invalid || this.adding()) {
      this.form.markAllAsTouched();
      return;
    }
    const email = this.form.getRawValue().email.trim();
    this.adding.set(true);
    this.addError.set(null);
    this.projectService.addMember(this.projectId(), email).subscribe({
      next: (member) => {
        this.adding.set(false);
        this.form.reset();
        this.notify.success(`${member.firstName} ${member.lastName} was added to the project`);
        this.changed.emit();
      },
      error: (error: unknown) => {
        this.adding.set(false);
        // 404: nobody registered with that email; 409: already a member. Both read well as-is.
        this.addError.set(errorMessage(error));
      },
    });
  }

  protected remove(member: Member): void {
    confirm(this.dialog, {
      title: 'Remove member',
      message: `Remove ${member.firstName} ${member.lastName} from this project? Their unfinished tasks here will become unassigned.`,
      confirmLabel: 'Remove',
    })
      .pipe(
        filter(Boolean),
        switchMap(() => this.projectService.removeMember(this.projectId(), member.userId)),
      )
      .subscribe({
        next: () => {
          this.notify.success(`${member.firstName} ${member.lastName} was removed`);
          this.changed.emit();
        },
        error: (error: unknown) => this.notify.error(error),
      });
  }
}
