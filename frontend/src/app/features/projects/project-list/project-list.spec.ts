import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { Role } from '../../../core/auth/auth.models';
import { AuthService } from '../../../core/auth/auth.service';
import { PROJECT } from '../../test-data';
import { ProjectService } from '../project.service';
import { ProjectList } from './project-list';

describe('ProjectList', () => {
  let fixture: ComponentFixture<ProjectList>;
  let page: HTMLElement;
  const list = vi.fn();

  async function render(role: Role): Promise<void> {
    list
      .mockReset()
      .mockReturnValue(
        of({ content: [PROJECT], page: 0, size: 10, totalElements: 1, totalPages: 1 }),
      );
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ProjectService, useValue: { list } },
        { provide: AuthService, useValue: { hasRole: (...roles: Role[]) => roles.includes(role) } },
      ],
    });
    fixture = TestBed.createComponent(ProjectList);
    page = fixture.nativeElement;
    await fixture.whenStable();
  }

  it('loads the first page, newest first, and shows each project', async () => {
    await render('EMPLOYEE');

    expect(list).toHaveBeenCalledWith('', { page: 0, size: 10, sort: 'createdAt,desc' });
    expect(page.querySelector('.project-card')?.textContent).toContain('Apollo');
    expect(page.querySelector('.project-card')?.getAttribute('href')).toBe('/projects/10');
  });

  it('shows New project to Managers and Admins only', async () => {
    await render('EMPLOYEE');
    expect(page.textContent).not.toContain('New project');

    TestBed.resetTestingModule();
    await render('MANAGER');
    expect(page.textContent).toContain('New project');
  });

  it('searches after a pause in typing', async () => {
    await render('EMPLOYEE');
    vi.useFakeTimers();
    try {
      const input = page.querySelector<HTMLInputElement>('input')!;
      input.value = 'apo';
      input.dispatchEvent(new Event('input'));
      vi.advanceTimersByTime(300);
      fixture.detectChanges();
      await vi.runAllTimersAsync();

      expect(list).toHaveBeenLastCalledWith('apo', { page: 0, size: 10, sort: 'createdAt,desc' });
    } finally {
      vi.useRealTimers();
    }
  });
});
