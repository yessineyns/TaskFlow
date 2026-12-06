import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { Observable, Subject, of } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { NotifyService } from '../../../shared/notify.service';
import { BOB, MEMBERS, OLIVIA, PROJECT, task } from '../../test-data';
import { Board as BoardData, Task } from '../task.models';
import { TaskService } from '../task.service';
import { Board } from './board';

describe('Board', () => {
  let fixture: ComponentFixture<Board>;
  let page: HTMLElement;
  let server: Subject<Task>;
  const api = { board: vi.fn(), changeStatus: vi.fn() };
  const notify = { success: vi.fn(), error: vi.fn() };

  // Bob is the assignee of "Build rocket", Eve reported it; "Paint" is unassigned and reported by Eve.
  const rocket = task({ id: 1, title: 'Build rocket', version: 3 });
  const paint = task({ id: 2, title: 'Paint', assignee: null, priority: 'LOW' });

  function boardData(): BoardData {
    return {
      projectId: PROJECT.id,
      columns: [
        { status: 'TODO', tasks: [rocket, paint] },
        { status: 'IN_PROGRESS', tasks: [] },
        { status: 'DONE', tasks: [] },
      ],
    };
  }

  async function render(user = BOB): Promise<void> {
    server = new Subject<Task>();
    api.board.mockReset().mockReturnValue(of(boardData()));
    api.changeStatus.mockReset().mockReturnValue(server as Observable<Task>);
    notify.error.mockReset();
    TestBed.configureTestingModule({
      providers: [
        { provide: TaskService, useValue: api },
        { provide: AuthService, useValue: { user: () => user } },
        { provide: NotifyService, useValue: notify },
        { provide: MatDialog, useValue: { open: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(Board);
    fixture.componentRef.setInput('project', PROJECT);
    fixture.componentRef.setInput('members', MEMBERS);
    page = fixture.nativeElement;
    await fixture.whenStable();
  }

  const titlesIn = (status: string) =>
    Array.from(page.querySelectorAll(`.column[data-status=${status}] .card .title`)).map((el) =>
      el.textContent?.trim(),
    );

  it('shows three columns with counts', async () => {
    await render();
    expect(page.querySelectorAll('.column')).toHaveLength(3);
    expect(titlesIn('TODO')).toEqual(['Build rocket', 'Paint']);
    expect(page.querySelector('.column[data-status=TODO] .count')?.textContent).toBe('2');
  });

  it('moves the card at once, then keeps the server version (new version number)', async () => {
    await render();

    fixture.componentInstance.move(rocket, 'IN_PROGRESS');
    await fixture.whenStable();
    expect(titlesIn('IN_PROGRESS')).toEqual(['Build rocket']);
    expect(page.querySelector('[data-task-id="1"]')?.classList).toContain('saving');
    expect(api.changeStatus).toHaveBeenCalledWith(1, 'IN_PROGRESS', 3);

    server.next({ ...rocket, status: 'IN_PROGRESS', version: 4 });
    server.complete();
    await fixture.whenStable();

    expect(titlesIn('IN_PROGRESS')).toEqual(['Build rocket']);
    expect(page.querySelector('[data-task-id="1"]')?.classList).not.toContain('saving');
  });

  it('puts the card back when the server refuses the move', async () => {
    await render();

    fixture.componentInstance.move(rocket, 'DONE');
    await fixture.whenStable();
    expect(titlesIn('DONE')).toEqual(['Build rocket']);

    server.error(new HttpErrorResponse({ status: 403, error: { detail: 'Not allowed' } }));
    await fixture.whenStable();

    expect(titlesIn('DONE')).toEqual([]);
    expect(titlesIn('TODO')).toEqual(['Build rocket', 'Paint']);
    expect(notify.error).toHaveBeenCalledOnce();
    expect(api.board).toHaveBeenCalledTimes(1); // no reload for a plain refusal
  });

  it('on a 409 rolls back and reloads the board to show the other change', async () => {
    await render();

    fixture.componentInstance.move(rocket, 'DONE');
    server.error(
      new HttpErrorResponse({
        status: 409,
        error: { detail: 'This task was changed by someone else.' },
      }),
    );
    await fixture.whenStable();

    expect(notify.error).toHaveBeenCalledOnce();
    expect(api.board).toHaveBeenCalledTimes(2);
  });

  it('does not let someone without rights move a card', async () => {
    await render(BOB);
    // Bob is not the assignee or reporter of "Paint", and not the owner.
    fixture.componentInstance.move(paint, 'DONE');

    expect(api.changeStatus).not.toHaveBeenCalled();
    expect(page.querySelector('[data-task-id="2"]')?.classList).toContain('locked');
    expect(page.querySelector('[data-task-id="2"] button[aria-label^=Move]')).toBeNull();
  });

  it('the owner can move any card', async () => {
    await render(OLIVIA);
    fixture.componentInstance.move(paint, 'DONE');
    expect(api.changeStatus).toHaveBeenCalledWith(2, 'DONE', paint.version);
  });
});
