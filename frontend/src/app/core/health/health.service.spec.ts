import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { BackendStatus, HealthService } from './health.service';

describe('HealthService', () => {
  let service: HealthService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(HealthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('reports UP when the backend says UP', () => {
    let result: BackendStatus | undefined;
    service.checkBackend().subscribe((status) => (result = status));

    http.expectOne('/actuator/health').flush({ status: 'UP' });

    expect(result).toBe('UP');
  });

  it('reports DOWN when the backend cannot be reached', () => {
    let result: BackendStatus | undefined;
    service.checkBackend().subscribe((status) => (result = status));

    http.expectOne('/actuator/health').flush(null, { status: 503, statusText: 'Unavailable' });

    expect(result).toBe('DOWN');
  });
});
