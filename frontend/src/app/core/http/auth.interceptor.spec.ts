import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../auth/auth.service';
import { authInterceptor, unauthorizedInterceptor } from './auth.interceptor';

describe('HTTP interceptors', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let token: string | null;
  const sessionExpired = vi.fn();

  beforeEach(() => {
    token = 'token-123';
    sessionExpired.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor, unauthorizedInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { token: () => token, sessionExpired } },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('adds the bearer token to API calls', () => {
    http.get('/api/v1/projects').subscribe();
    expect(backend.expectOne('/api/v1/projects').request.headers.get('Authorization')).toBe(
      'Bearer token-123',
    );
  });

  it('never sends the token to other sites', () => {
    http.get('https://example.com/api/v1/projects').subscribe();
    expect(
      backend.expectOne('https://example.com/api/v1/projects').request.headers.has('Authorization'),
    ).toBe(false);
  });

  it('sends no header when signed out', () => {
    token = null;
    http.get('/api/v1/projects').subscribe();
    expect(backend.expectOne('/api/v1/projects').request.headers.has('Authorization')).toBe(false);
  });

  it('ends the session on a 401 from the API and still passes the error on', () => {
    let failed = false;
    http.get('/api/v1/projects').subscribe({ error: () => (failed = true) });
    backend.expectOne('/api/v1/projects').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(sessionExpired).toHaveBeenCalledOnce();
    expect(failed).toBe(true);
  });

  it('treats a 401 on login as wrong credentials, not an ended session', () => {
    http.post('/api/v1/auth/login', {}).subscribe({ error: () => undefined });
    backend
      .expectOne('/api/v1/auth/login')
      .flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(sessionExpired).not.toHaveBeenCalled();
  });

  it('leaves a 403 alone: the user is signed in but not allowed', () => {
    http.get('/api/v1/users').subscribe({ error: () => undefined });
    backend.expectOne('/api/v1/users').flush(null, { status: 403, statusText: 'Forbidden' });

    expect(sessionExpired).not.toHaveBeenCalled();
  });
});
