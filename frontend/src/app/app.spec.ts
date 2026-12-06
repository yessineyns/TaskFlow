import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';
import { SESSION_STORAGE_KEY } from './core/auth/auth.service';
import { TEST_USER } from './core/auth/test-data';

/** The real route table: who ends up where. */
describe('app routes', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
  });

  function signIn(role = TEST_USER.role): void {
    localStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({ token: 't', expiresAt: Date.now() + 60_000, user: { ...TEST_USER, role } }),
    );
  }

  it('sends a signed-out visitor to login, keeping the page they wanted', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/projects');

    expect(TestBed.inject(Router).url).toBe('/login?returnUrl=%2Fprojects');
    expect(harness.routeNativeElement?.textContent).toContain('Sign in to TaskFlow');
  });

  it('shows the shell with the user name once signed in', async () => {
    signIn();
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/');

    expect(TestBed.inject(Router).url).toBe('/dashboard');
    expect(harness.fixture.nativeElement.textContent).toContain('Welcome back, Eve');
  });

  it('hides the Users link and blocks /admin for non-admins', async () => {
    signIn('MANAGER');
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/admin');

    expect(TestBed.inject(Router).url).toBe('/dashboard');
    expect(harness.fixture.nativeElement.textContent).not.toContain('Users');
  });

  it('lets admins open /admin', async () => {
    signIn('ADMIN');
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/admin');

    expect(TestBed.inject(Router).url).toBe('/admin');
    expect(harness.fixture.nativeElement.textContent).toContain('Search name or email');
  });
});
