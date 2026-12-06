import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { Role } from './auth.models';
import { authGuard, guestGuard, roleGuard } from './auth.guards';
import { AuthService } from './auth.service';

describe('route guards', () => {
  let signedIn: boolean;
  let role: Role;

  beforeEach(() => {
    signedIn = false;
    role = 'EMPLOYEE';
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            hasValidSession: () => signedIn,
            hasRole: (...roles: Role[]) => roles.includes(role),
          },
        },
      ],
    });
  });

  const route = {} as ActivatedRouteSnapshot;
  const state = (url: string) => ({ url }) as RouterStateSnapshot;
  const serialize = (result: unknown) => TestBed.inject(Router).serializeUrl(result as UrlTree);

  it('authGuard lets signed-in users through', () => {
    signedIn = true;
    expect(TestBed.runInInjectionContext(() => authGuard(route, state('/projects')))).toBe(true);
  });

  it('authGuard sends others to login and remembers where they were going', () => {
    const result = TestBed.runInInjectionContext(() => authGuard(route, state('/projects?page=2')));
    expect(serialize(result)).toBe('/login?returnUrl=%2Fprojects%3Fpage%3D2');
  });

  it('guestGuard sends signed-in users to the dashboard', () => {
    signedIn = true;
    expect(serialize(TestBed.runInInjectionContext(() => guestGuard(route, state('/login'))))).toBe(
      '/dashboard',
    );
  });

  it('guestGuard lets signed-out users see login', () => {
    expect(TestBed.runInInjectionContext(() => guestGuard(route, state('/login')))).toBe(true);
  });

  it('roleGuard allows only the listed roles', () => {
    signedIn = true;
    const adminOnly = roleGuard('ADMIN');

    expect(serialize(TestBed.runInInjectionContext(() => adminOnly({}, [], {} as never)))).toBe(
      '/dashboard',
    );

    role = 'ADMIN';
    expect(TestBed.runInInjectionContext(() => adminOnly({}, [], {} as never))).toBe(true);
  });
});
