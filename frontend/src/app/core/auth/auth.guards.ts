import { inject } from '@angular/core';
import { CanActivateFn, CanMatchFn, Router } from '@angular/router';
import { Role } from './auth.models';
import { AuthService } from './auth.service';

/** Signed-in pages. Others go to login, with the page they wanted kept in returnUrl. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  if (auth.hasValidSession()) {
    return true;
  }
  return inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};

/** Login and register. Someone already signed in goes straight to the app. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.hasValidSession() ? inject(Router).createUrlTree(['/dashboard']) : true;
};

/**
 * Pages for some roles only, such as /admin. Used with canMatch, so the page's code is not
 * even downloaded for other users. The backend still checks every request.
 */
export function roleGuard(...roles: Role[]): CanMatchFn {
  return () => {
    const auth = inject(AuthService);
    return auth.hasValidSession() && auth.hasRole(...roles)
      ? true
      : inject(Router).createUrlTree(['/dashboard']);
  };
}
