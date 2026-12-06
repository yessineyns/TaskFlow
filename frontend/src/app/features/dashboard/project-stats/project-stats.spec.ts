import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { BOB, EVE, OLIVIA } from '../../test-data';
import { ProjectStats as Stats } from '../dashboard.models';
import { DashboardService } from '../dashboard.service';
import { ProjectStats, percentOf } from './project-stats';

const summary = (u: typeof EVE) => ({
  id: u.id,
  email: u.email,
  firstName: u.firstName,
  lastName: u.lastName,
});

function stats(overrides: Partial<Stats> = {}): Stats {
  return {
    projectId: 10,
    totalTasks: 6,
    byStatus: { TODO: 3, IN_PROGRESS: 1, DONE: 2 },
    byPriority: { LOW: 1, MEDIUM: 2, HIGH: 2, CRITICAL: 1 },
    overdue: 1,
    unassignedOpen: 2,
    completionRate: 33,
    completedLast7Days: 2,
    workload: [
      { user: summary(EVE), todo: 2, inProgress: 2, open: 4, overdue: 1 },
      { user: summary(BOB), todo: 1, inProgress: 0, open: 1, overdue: 0 },
      { user: summary(OLIVIA), todo: 0, inProgress: 0, open: 0, overdue: 0 },
    ],
    ...overrides,
  };
}

describe('ProjectStats', () => {
  let fixture: ComponentFixture<ProjectStats>;
  let page: HTMLElement;

  async function render(data: Stats): Promise<void> {
    TestBed.configureTestingModule({
      providers: [{ provide: DashboardService, useValue: { projectStats: () => of(data) } }],
    });
    fixture = TestBed.createComponent(ProjectStats);
    fixture.componentRef.setInput('projectId', 10);
    page = fixture.nativeElement;
    await fixture.whenStable();
  }

  it('writes every number as text, not only as bar length', async () => {
    await render(stats());
    const text = page.textContent!;
    expect(text).toContain('33%');
    expect(page.querySelector('[role=meter]')?.getAttribute('aria-valuenow')).toBe('33');
    expect(
      Array.from(page.querySelectorAll('.legend li')).map((li) => li.textContent?.trim()),
    ).toContain('To Do 3');
    expect(page.querySelector('.split')?.getAttribute('aria-label')).toBe(
      'To Do 3, In Progress 1, Done 2',
    );
  });

  it('scales priority bars to the biggest count', async () => {
    await render(stats());
    const widths = Array.from(page.querySelectorAll<HTMLElement>('.bars .bar')).map(
      (bar) => bar.style.width,
    );
    // Critical, High, Medium, Low: 1 and 2 of a max of 2
    expect(widths).toEqual(['50%', '100%', '100%', '50%']);
  });

  it('lists every member, with workload bars relative to the busiest one', async () => {
    await render(stats());
    const rows = page.querySelectorAll('.workload tbody tr');
    expect(rows).toHaveLength(3);
    expect(rows[0].textContent).toContain('Eve Member');
    expect((rows[0].querySelector('.stack') as HTMLElement).style.width).toBe('100%');
    expect((rows[1].querySelector('.stack') as HTMLElement).style.width).toBe('25%');
    expect(rows[2].querySelectorAll('.segment')).toHaveLength(0);
  });

  it('copes with an empty project', async () => {
    await render(
      stats({
        totalTasks: 0,
        byStatus: { TODO: 0, IN_PROGRESS: 0, DONE: 0 },
        byPriority: { LOW: 0, MEDIUM: 0, HIGH: 0, CRITICAL: 0 },
        completionRate: 0,
        workload: [],
      }),
    );
    expect(page.textContent).toContain('No tasks yet.');
    expect(page.querySelector('.bars .bar')?.getAttribute('style')).toContain('width: 0%');
  });

  it('percentOf never divides by zero', () => {
    expect(percentOf(3, 0)).toBe(0);
    expect(percentOf(1, 4)).toBe(25);
  });
});
