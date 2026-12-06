import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { User } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { ProjectService } from '../projects/project.service';
import { ADMIN, EVE, PROJECT, task } from '../test-data';
import { Dashboard } from './dashboard';
import { Dashboard as DashboardData } from './dashboard.models';
import { DashboardService } from './dashboard.service';

describe('Dashboard', () => {
  let fixture: ComponentFixture<Dashboard>;
  let page: HTMLElement;
  const projectStats = vi.fn();

  const numbers: DashboardData = {
    myOpenTasks: 4,
    myInProgress: 1,
    myOverdue: 2,
    dueThisWeek: 3,
    myProjects: 2,
    platform: null,
  };

  async function render(user: User, data: DashboardData, projects = [PROJECT]): Promise<void> {
    projectStats.mockReset().mockReturnValue(
      of({
        projectId: PROJECT.id,
        totalTasks: 0,
        byStatus: { TODO: 0, IN_PROGRESS: 0, DONE: 0 },
        byPriority: { LOW: 0, MEDIUM: 0, HIGH: 0, CRITICAL: 0 },
        overdue: 0,
        unassignedOpen: 0,
        completionRate: 0,
        completedLast7Days: 0,
        workload: [],
      }),
    );
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: { user: () => user } },
        {
          provide: DashboardService,
          useValue: {
            dashboard: () => of(data),
            myOpenTasks: () =>
              of([task({ title: 'Launch', overdue: true, dueDate: '2026-12-01' })]),
            projectStats,
          },
        },
        {
          provide: ProjectService,
          useValue: {
            list: () =>
              of({
                content: projects,
                page: 0,
                size: 100,
                totalElements: projects.length,
                totalPages: 1,
              }),
          },
        },
      ],
    });
    fixture = TestBed.createComponent(Dashboard);
    page = fixture.nativeElement;
    await fixture.whenStable();
  }

  const tile = (label: string) =>
    Array.from(page.querySelectorAll('app-stat-tile'))
      .find((t) => t.textContent?.includes(label))
      ?.querySelector('.value')?.textContent;

  it('shows my numbers as tiles', async () => {
    await render(EVE, numbers);
    expect(page.querySelector('h1')?.textContent).toContain('Welcome back, Eve');
    expect(tile('My open tasks')).toBe('4');
    expect(tile('Overdue')).toBe('2');
    expect(tile('Due this week')).toBe('3');
  });

  it('marks overdue in red only when there is something overdue', async () => {
    await render(EVE, numbers);
    const overdue = Array.from(page.querySelectorAll('app-stat-tile')).find((t) =>
      t.textContent?.includes('Overdue'),
    );
    expect(overdue?.querySelector('.tile')?.classList).toContain('alert');
  });

  it('shows platform totals only when the server sends them (Admins)', async () => {
    await render(EVE, numbers);
    expect(page.textContent).not.toContain('Platform');

    TestBed.resetTestingModule();
    await render(ADMIN, { ...numbers, platform: { users: 12, projects: 3, tasks: 40 } });
    expect(page.textContent).toContain('Platform');
    expect(tile('Users')).toBe('12');
  });

  it('lists my next tasks with a link to their project', async () => {
    await render(EVE, numbers);
    const link = page.querySelector('.my-tasks a');
    expect(link?.textContent).toContain('Launch');
    expect(link?.getAttribute('href')).toBe('/projects/10');
    expect(page.querySelector('.my-tasks .overdue')).not.toBeNull();
  });

  it('shows statistics for the first project by default', async () => {
    await render(EVE, numbers);
    expect(projectStats).toHaveBeenCalledWith(PROJECT.id);
  });

  it('suggests joining a project when there is none', async () => {
    await render(EVE, numbers, []);
    expect(page.textContent).toContain('You are not in any project yet.');
    expect(projectStats).not.toHaveBeenCalled();
  });
});
