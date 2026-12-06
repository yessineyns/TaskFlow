import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { TaskService } from './task.service';

describe('TaskService', () => {
  let service: TaskService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(TaskService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends only the filters that are set, plus paging and sort', () => {
    service
      .search(
        10,
        { search: 'rocket', status: null, overdue: false, assigneeId: 3 },
        { page: 2, size: 20, sort: 'priority,desc' },
      )
      .subscribe();

    const request = http.expectOne((r) => r.url === '/api/v1/projects/10/tasks');
    expect(request.request.params.keys().sort()).toEqual([
      'assigneeId',
      'page',
      'search',
      'size',
      'sort',
    ]);
    expect(request.request.params.get('sort')).toBe('priority,desc');
    request.flush({ content: [], page: 2, size: 20, totalElements: 0, totalPages: 0 });
  });

  it('sends overdue only when it is true', () => {
    service.search(10, { overdue: true }, { page: 0, size: 10 }).subscribe();
    expect(
      http.expectOne((r) => r.url === '/api/v1/projects/10/tasks').request.params.get('overdue'),
    ).toBe('true');
  });

  it('a status change carries the version for optimistic locking', () => {
    service.changeStatus(100, 'DONE', 4).subscribe();
    const request = http.expectOne('/api/v1/tasks/100/status');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ status: 'DONE', version: 4 });
  });

  it('unassigning sends an explicit null', () => {
    service.assign(100, null).subscribe();
    expect(http.expectOne('/api/v1/tasks/100/assignee').request.body).toEqual({ assigneeId: null });
  });
});
