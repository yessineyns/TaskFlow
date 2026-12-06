import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService, SESSION_STORAGE_KEY } from './auth.service';
import { TEST_USER, authResponse } from './test-data';

describe('AuthService', () => {
  let http: HttpTestingController;

  function create(): AuthService {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    return TestBed.inject(AuthService);
  }

  function storeSession(expiresAt: number, user = TEST_USER): void {
    localStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({ token: 'saved-token', expiresAt, user }),
    );
  }

  beforeEach(() => localStorage.clear());
  afterEach(() => http.verify());

  it('login keeps the token and user in a signal and in localStorage', () => {
    const auth = create();

    let signedIn: unknown;
    auth
      .login({ email: 'eve@example.com', password: 'Secret123' })
      .subscribe((user) => (signedIn = user));
    const request = http.expectOne('/api/v1/auth/login');
    expect(request.request.method).toBe('POST');
    request.flush(authResponse());

    expect(signedIn).toEqual(TEST_USER);
    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.token()).toBe('token-123');
    expect(auth.user()?.firstName).toBe('Eve');
    const saved = JSON.parse(localStorage.getItem(SESSION_STORAGE_KEY)!);
    expect(saved.token).toBe('token-123');
    expect(saved.expiresAt).toBeGreaterThan(Date.now() + 3500 * 1000);
  });

  it('register signs the new user in', () => {
    const auth = create();

    auth
      .register({
        email: 'eve@example.com',
        password: 'Secret123',
        firstName: 'Eve',
        lastName: 'Martin',
      })
      .subscribe();
    http.expectOne('/api/v1/auth/register').flush(authResponse());

    expect(auth.isAuthenticated()).toBe(true);
  });

  it('a failed login leaves the user signed out', () => {
    const auth = create();

    auth
      .login({ email: 'eve@example.com', password: 'wrong' })
      .subscribe({ error: () => undefined });
    http
      .expectOne('/api/v1/auth/login')
      .flush({ detail: 'Invalid email or password' }, { status: 401, statusText: 'Unauthorized' });

    expect(auth.isAuthenticated()).toBe(false);
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('restores a saved session after a page reload', () => {
    storeSession(Date.now() + 60_000);

    const auth = create();

    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.token()).toBe('saved-token');
  });

  it('ignores an expired or unreadable saved session', () => {
    storeSession(Date.now() - 1);
    expect(create().isAuthenticated()).toBe(false);
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();

    TestBed.resetTestingModule();
    localStorage.setItem(SESSION_STORAGE_KEY, '{not json');
    expect(create().isAuthenticated()).toBe(false);
  });

  it('logout forgets the session and goes to the login page', () => {
    storeSession(Date.now() + 60_000);
    const auth = create();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    auth.logout();

    expect(auth.isAuthenticated()).toBe(false);
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('hasValidSession drops a session that expired while the app was open', () => {
    vi.useFakeTimers();
    try {
      storeSession(Date.now() + 1_000);
      const auth = create();
      expect(auth.hasValidSession()).toBe(true);

      vi.advanceTimersByTime(1_001);

      expect(auth.hasValidSession()).toBe(false);
      expect(auth.isAuthenticated()).toBe(false);
    } finally {
      vi.useRealTimers();
    }
  });

  it('hasRole checks the current user role', () => {
    storeSession(Date.now() + 60_000, { ...TEST_USER, role: 'MANAGER' });
    const auth = create();

    expect(auth.hasRole('MANAGER')).toBe(true);
    expect(auth.hasRole('ADMIN', 'MANAGER')).toBe(true);
    expect(auth.hasRole('ADMIN')).toBe(false);
    expect(auth.isAdmin()).toBe(false);
  });

  it('refreshProfile picks up a role changed by an Admin', () => {
    storeSession(Date.now() + 60_000);
    const auth = create();

    auth.refreshProfile().subscribe();
    http.expectOne('/api/v1/auth/me').flush({ ...TEST_USER, role: 'ADMIN' });

    expect(auth.isAdmin()).toBe(true);
    expect(JSON.parse(localStorage.getItem(SESSION_STORAGE_KEY)!).user.role).toBe('ADMIN');
  });

  it('refreshProfile does nothing when signed out', () => {
    const auth = create();
    let result: unknown = 'pending';

    auth.refreshProfile().subscribe((value) => (result = value));

    expect(result).toBeNull();
    http.expectNone('/api/v1/auth/me');
  });
});
