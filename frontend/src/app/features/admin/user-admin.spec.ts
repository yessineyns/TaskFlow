import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { of, throwError } from 'rxjs';
import { User } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { NotifyService } from '../../shared/notify.service';
import { ADMIN, BOB, EVE } from '../test-data';
import { UserAdmin } from './user-admin';
import { UserAdminService } from './user-admin.service';

describe('UserAdmin', () => {
  let fixture: ComponentFixture<UserAdmin>;
  let component: UserAdmin & {
    changeRole(u: User, r: string): void;
    setEnabled(u: User, e: boolean): void;
  };
  let page: HTMLElement;
  const api = { search: vi.fn(), changeRole: vi.fn(), setEnabled: vi.fn() };
  const dialog = { open: vi.fn() };
  const notify = { success: vi.fn(), error: vi.fn() };

  beforeEach(async () => {
    Object.values(api).forEach((fn) => fn.mockReset());
    [dialog.open, notify.success, notify.error].forEach((fn) => fn.mockReset());
    api.search.mockReturnValue(
      of({ content: [ADMIN, EVE, BOB], page: 0, size: 10, totalElements: 3, totalPages: 1 }),
    );
    TestBed.configureTestingModule({
      providers: [
        { provide: UserAdminService, useValue: api },
        { provide: AuthService, useValue: { user: () => ADMIN } },
        { provide: MatDialog, useValue: dialog },
        { provide: NotifyService, useValue: notify },
      ],
    });
    fixture = TestBed.createComponent(UserAdmin);
    component = fixture.componentInstance as typeof component;
    page = fixture.nativeElement;
    await fixture.whenStable();
  });

  const row = (name: string) =>
    Array.from(page.querySelectorAll('tr.mat-mdc-row')).find((r) => r.textContent?.includes(name))!;

  it('loads the newest users first', () => {
    expect(api.search).toHaveBeenCalledWith({}, { page: 0, size: 10, sort: 'createdAt,desc' });
    expect(page.querySelectorAll('tr.mat-mdc-row')).toHaveLength(3);
  });

  it('locks the role and account controls on my own row', () => {
    const me = row('Ada Admin');
    expect(me.textContent).toContain('you');
    expect(me.querySelector('mat-select')?.getAttribute('aria-disabled')).toBe('true');
    expect(me.querySelector('mat-slide-toggle button')?.hasAttribute('disabled')).toBe(true);
    expect(row('Eve Member').querySelector('mat-select')?.getAttribute('aria-disabled')).toBe(
      'false',
    );
  });

  it('changes a role and shows the saved value', async () => {
    api.changeRole.mockReturnValue(of({ ...EVE, role: 'MANAGER' }));

    component.changeRole(EVE, 'MANAGER');
    await fixture.whenStable();

    expect(api.changeRole).toHaveBeenCalledWith(EVE.id, 'MANAGER');
    expect(notify.success).toHaveBeenCalledWith('Eve is now Manager');
  });

  it('asks before disabling an account, and does nothing if cancelled', () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(false) });

    component.setEnabled(EVE, false);

    expect(dialog.open).toHaveBeenCalledOnce();
    expect(api.setEnabled).not.toHaveBeenCalled();
  });

  it('disables after confirmation; enabling needs no confirmation', () => {
    dialog.open.mockReturnValue({ afterClosed: () => of(true) });
    api.setEnabled.mockReturnValue(of({ ...EVE, enabled: false }));

    component.setEnabled(EVE, false);
    expect(api.setEnabled).toHaveBeenCalledWith(EVE.id, false);

    api.setEnabled.mockReturnValue(of({ ...EVE, enabled: true }));
    component.setEnabled({ ...EVE, enabled: false }, true);
    expect(dialog.open).toHaveBeenCalledOnce();
    expect(api.setEnabled).toHaveBeenLastCalledWith(EVE.id, true);
  });

  it('reloads to show the real values when the server refuses', async () => {
    api.changeRole.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 409, error: { detail: 'No' } })),
    );

    component.changeRole(BOB, 'ADMIN');
    await fixture.whenStable();

    expect(notify.error).toHaveBeenCalledOnce();
    expect(api.search).toHaveBeenCalledTimes(2);
  });

  it('filters by role and account status after a pause', async () => {
    vi.useFakeTimers();
    try {
      const form = (component as unknown as { filters: { patchValue(v: object): void } }).filters;
      form.patchValue({ role: 'MANAGER', enabled: false });
      vi.advanceTimersByTime(300);
      await vi.runAllTimersAsync();

      expect(api.search).toHaveBeenLastCalledWith(
        { search: null, role: 'MANAGER', enabled: false },
        { page: 0, size: 10, sort: 'createdAt,desc' },
      );
    } finally {
      vi.useRealTimers();
    }
  });
});
