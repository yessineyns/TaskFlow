import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormGroup } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { of } from 'rxjs';
import { User } from '../../../core/auth/auth.models';
import { AuthService } from '../../../core/auth/auth.service';
import { BOB, EVE, MEMBERS, OLIVIA, PROJECT, task } from '../../test-data';
import { Task } from '../task.models';
import { TaskService } from '../task.service';
import { TaskFormData, TaskFormDialog } from './task-form-dialog';

describe('TaskFormDialog', () => {
  let fixture: ComponentFixture<TaskFormDialog>;
  const close = vi.fn();
  const api = {
    create: vi.fn(),
    update: vi.fn(),
    changeStatus: vi.fn(),
    assign: vi.fn(),
    delete: vi.fn(),
  };

  function open(user: User, data: Partial<TaskFormData> = {}): FormGroup {
    TestBed.configureTestingModule({
      providers: [
        { provide: MAT_DIALOG_DATA, useValue: { project: PROJECT, members: MEMBERS, ...data } },
        { provide: MatDialogRef, useValue: { close } },
        { provide: TaskService, useValue: api },
        { provide: AuthService, useValue: { user: () => user } },
      ],
    });
    fixture = TestBed.createComponent(TaskFormDialog);
    fixture.detectChanges();
    return (fixture.componentInstance as unknown as { form: FormGroup }).form;
  }

  function submit(): void {
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('button[type=submit]')!
      .click();
  }

  beforeEach(() => {
    close.mockReset();
    Object.values(api).forEach((fn) => fn.mockReset());
  });

  it('creates a task with trimmed values and the chosen assignee', () => {
    api.create.mockReturnValue(of(task()));
    const form = open(EVE);
    form.patchValue({
      title: '  Build rocket ',
      priority: 'HIGH',
      dueDate: new Date(2099, 0, 15),
      assigneeId: BOB.id,
    });

    submit();

    expect(api.create).toHaveBeenCalledWith(PROJECT.id, {
      title: 'Build rocket',
      description: null,
      priority: 'HIGH',
      dueDate: '2099-01-15',
      assigneeId: BOB.id,
    });
    expect(close).toHaveBeenCalledWith('saved');
  });

  it('does not submit without a title', () => {
    open(EVE);
    submit();
    expect(api.create).not.toHaveBeenCalled();
  });

  it('sends only what changed, chaining the version from each answer to the next call', () => {
    const original = task({ version: 3 });
    const afterEdit: Task = { ...original, title: 'Build a bigger rocket', version: 4 };
    const afterMove: Task = { ...afterEdit, status: 'IN_PROGRESS', version: 5 };
    api.update.mockReturnValue(of(afterEdit));
    api.changeStatus.mockReturnValue(of(afterMove));
    api.assign.mockReturnValue(of({ ...afterMove, assignee: null, version: 6 }));
    const form = open(OLIVIA, { task: original });

    form.patchValue({ title: 'Build a bigger rocket', status: 'IN_PROGRESS', assigneeId: null });
    submit();

    expect(api.update).toHaveBeenCalledWith(
      100,
      expect.objectContaining({ title: 'Build a bigger rocket', version: 3 }),
    );
    expect(api.changeStatus).toHaveBeenCalledWith(100, 'IN_PROGRESS', 4);
    expect(api.assign).toHaveBeenCalledWith(100, null);
    expect(close).toHaveBeenCalledWith('saved');
  });

  it('skips the details call when only the status changed', () => {
    api.changeStatus.mockReturnValue(of(task({ status: 'DONE', version: 4 })));
    const form = open(OLIVIA, { task: task() });

    form.patchValue({ status: 'DONE' });
    submit();

    expect(api.update).not.toHaveBeenCalled();
    expect(api.assign).not.toHaveBeenCalled();
    expect(api.changeStatus).toHaveBeenCalledWith(100, 'DONE', 3);
  });

  it('lets the assignee change the status but nothing else', () => {
    const form = open(BOB, { task: task() });

    expect(form.controls['title'].disabled).toBe(true);
    expect(form.controls['priority'].disabled).toBe(true);
    expect(form.controls['assigneeId'].disabled).toBe(true);
    expect(form.controls['status'].enabled).toBe(true);
  });

  it('is read-only for a member with no rights on the task', () => {
    const outsider: User = { ...EVE, id: 50 };
    open(outsider, { task: task() });

    const page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain(
      'Only the reporter, the assignee, the project owner or an Admin',
    );
    expect(page.querySelector('button[type=submit]')).toBeNull();
  });
});
