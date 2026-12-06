import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { of, throwError } from 'rxjs';
import { NotifyService } from '../../../shared/notify.service';
import { MEMBERS, PROJECT } from '../../test-data';
import { ProjectService } from '../project.service';
import { MembersPanel } from './members-panel';

describe('MembersPanel', () => {
  let fixture: ComponentFixture<MembersPanel>;
  let page: HTMLElement;
  const projects = { addMember: vi.fn(), removeMember: vi.fn() };
  const dialog = { open: vi.fn() };
  const changed = vi.fn();

  async function render(canManage: boolean): Promise<void> {
    TestBed.configureTestingModule({
      providers: [
        { provide: ProjectService, useValue: projects },
        { provide: MatDialog, useValue: dialog },
        { provide: NotifyService, useValue: { success: vi.fn(), error: vi.fn() } },
      ],
    });
    fixture = TestBed.createComponent(MembersPanel);
    fixture.componentRef.setInput('projectId', PROJECT.id);
    fixture.componentRef.setInput('members', MEMBERS);
    fixture.componentRef.setInput('canManage', canManage);
    fixture.componentInstance.changed.subscribe(changed);
    page = fixture.nativeElement;
    await fixture.whenStable();
  }

  async function addByEmail(email: string): Promise<void> {
    const input = page.querySelector<HTMLInputElement>('input[type=email]')!;
    input.value = email;
    input.dispatchEvent(new Event('input'));
    page.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  beforeEach(() => {
    [projects.addMember, projects.removeMember, dialog.open, changed].forEach((fn) =>
      fn.mockReset(),
    );
  });

  it('lists members and marks the owner', async () => {
    await render(false);
    expect(page.querySelectorAll('mat-list-item')).toHaveLength(3);
    expect(page.querySelector('.owner-badge')?.closest('mat-list-item')?.textContent).toContain(
      'Olivia',
    );
  });

  it('hides the add form and remove buttons from regular members', async () => {
    await render(false);
    expect(page.querySelector('form')).toBeNull();
    expect(page.querySelector('button[aria-label^=Remove]')).toBeNull();
  });

  it('never offers to remove the owner', async () => {
    await render(true);
    const removable = Array.from(page.querySelectorAll('button[aria-label^=Remove]')).map((b) =>
      b.getAttribute('aria-label'),
    );
    expect(removable).toEqual(['Remove Eve Member', 'Remove Bob Member']);
  });

  it('adds a member by email and tells the page to reload', async () => {
    await render(true);
    projects.addMember.mockReturnValue(of(MEMBERS[1]));

    await addByEmail(' eve@example.com ');

    expect(projects.addMember).toHaveBeenCalledWith(PROJECT.id, 'eve@example.com');
    expect(changed).toHaveBeenCalledOnce();
  });

  it('shows why an email could not be added', async () => {
    await render(true);
    projects.addMember.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 404,
            error: { detail: 'User with email x@example.com was not found' },
          }),
      ),
    );

    await addByEmail('x@example.com');

    expect(page.querySelector('[role=alert]')?.textContent).toContain('was not found');
    expect(changed).not.toHaveBeenCalled();
  });

  it('removes a member only after confirmation', async () => {
    await render(true);
    projects.removeMember.mockReturnValue(of(undefined));
    dialog.open
      .mockReturnValueOnce({ afterClosed: () => of(false) })
      .mockReturnValueOnce({ afterClosed: () => of(true) });
    const removeEve = () =>
      page.querySelector<HTMLButtonElement>('button[aria-label="Remove Eve Member"]')!.click();

    removeEve();
    expect(projects.removeMember).not.toHaveBeenCalled();

    removeEve();
    expect(projects.removeMember).toHaveBeenCalledWith(PROJECT.id, 2);
    expect(changed).toHaveBeenCalledOnce();
  });
});
