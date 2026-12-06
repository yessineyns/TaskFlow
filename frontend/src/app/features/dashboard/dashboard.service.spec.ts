import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { task } from '../test-data';
import { DashboardService } from './dashboard.service';

describe('DashboardService', () => {
  it('merges my In Progress and To Do tasks, soonest due first, no date last', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    let titles: string[] = [];

    TestBed.inject(DashboardService)
      .myOpenTasks(3)
      .subscribe((tasks) => (titles = tasks.map((t) => t.title)));

    const page = (tasks: unknown[]) => ({
      content: tasks,
      page: 0,
      size: 3,
      totalElements: tasks.length,
      totalPages: 1,
    });
    http
      .expectOne((r) => r.url === '/api/v1/tasks/mine' && r.params.get('status') === 'IN_PROGRESS')
      .flush(
        page([
          task({ title: 'No date', dueDate: null }),
          task({ title: 'Friday', dueDate: '2026-12-11' }),
        ]),
      );
    http
      .expectOne((r) => r.url === '/api/v1/tasks/mine' && r.params.get('status') === 'TODO')
      .flush(page([task({ title: 'Monday', dueDate: '2026-12-07' })]));

    expect(titles).toEqual(['Monday', 'Friday', 'No date']);
    http.verify();
  });
});
