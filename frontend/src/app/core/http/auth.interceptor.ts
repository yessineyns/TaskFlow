import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { API_BASE } from '../api';
import { AuthService } from '../auth/auth.service';

/** Where a 401 means "wrong email or password", not "your session ended". */
const CREDENTIAL_ENDPOINTS = [`${API_BASE}/auth/login`, `${API_BASE}/auth/register`];

/** Adds the access token to our own API calls only, so it never leaks to another site. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const token = inject(AuthService).token();
  if (!token || !request.url.startsWith(`${API_BASE}/`)) {
    return next(request);
  }
  return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
};

/** Any 401 from the API (other than a failed login) means the session is over. */
export const unauthorizedInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  return next(request).pipe(
    catchError((error: unknown) => {
      if (
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        request.url.startsWith(`${API_BASE}/`) &&
        !CREDENTIAL_ENDPOINTS.includes(request.url)
      ) {
        auth.sessionExpired();
      }
      return throwError(() => error);
    }),
  );
};
