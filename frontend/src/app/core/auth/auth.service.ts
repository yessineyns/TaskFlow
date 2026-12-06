import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, catchError, map, of, tap } from 'rxjs';
import { API_BASE } from '../api';
import { AuthResponse, LoginRequest, RegisterRequest, Role, User } from './auth.models';

export const SESSION_STORAGE_KEY = 'taskflow.session';

interface Session {
  token: string;
  /** Epoch milliseconds after which the backend will refuse the token. */
  expiresAt: number;
  user: User;
}

/**
 * Holds the signed-in user. The session lives in a signal (so templates update by themselves)
 * and in localStorage (so a page reload keeps the user signed in). The server stays the
 * source of truth: this only decides what to show, never what is allowed.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly session = signal<Session | null>(readStoredSession());

  readonly user = computed(() => this.session()?.user ?? null);
  readonly token = computed(() => this.session()?.token ?? null);
  readonly isAuthenticated = computed(() => this.session() !== null);
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');

  login(request: LoginRequest): Observable<User> {
    return this.http.post<AuthResponse>(`${API_BASE}/auth/login`, request).pipe(
      tap((response) => this.start(response)),
      map((response) => response.user),
    );
  }

  register(request: RegisterRequest): Observable<User> {
    return this.http.post<AuthResponse>(`${API_BASE}/auth/register`, request).pipe(
      tap((response) => this.start(response)),
      map((response) => response.user),
    );
  }

  /** Signs out on purpose: forget the session and go to the login page. */
  logout(): void {
    this.clear();
    void this.router.navigate(['/login']);
  }

  /**
   * The backend refused our token (expired, or the account was disabled). Forget the session
   * and send the user to login, remembering where they were so they can come back after.
   * Before the first navigation the route guards do the redirect themselves.
   */
  sessionExpired(): void {
    const wasSignedIn = this.isAuthenticated();
    this.clear();
    if (wasSignedIn && this.router.navigated) {
      void this.router.navigate(['/login'], {
        queryParams: { returnUrl: this.router.url, expired: true },
      });
    }
  }

  /** True if signed in with a token that has not expired yet. An expired session is dropped. */
  hasValidSession(): boolean {
    const current = this.session();
    if (current && current.expiresAt <= Date.now()) {
      this.clear();
      return false;
    }
    return current !== null;
  }

  hasRole(...roles: Role[]): boolean {
    const role = this.user()?.role;
    return role !== undefined && roles.includes(role);
  }

  /**
   * Run once at startup. Reloads the profile with the stored token, so a role changed by an
   * Admin shows up straight away. A refused token is handled by the 401 interceptor; if the
   * server cannot be reached, the stored profile is kept.
   */
  refreshProfile(): Observable<User | null> {
    if (!this.hasValidSession()) {
      return of(null);
    }
    return this.http.get<User>(`${API_BASE}/auth/me`).pipe(
      tap((user) =>
        this.session.update((current) => (current ? this.store({ ...current, user }) : null)),
      ),
      catchError(() => of(null)),
    );
  }

  private start(response: AuthResponse): void {
    this.session.set(
      this.store({
        token: response.accessToken,
        expiresAt: Date.now() + response.expiresIn * 1000,
        user: response.user,
      }),
    );
  }

  private store(session: Session): Session {
    localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
    return session;
  }

  private clear(): void {
    localStorage.removeItem(SESSION_STORAGE_KEY);
    this.session.set(null);
  }
}

/** Reads the saved session, ignoring anything unreadable or already expired. */
function readStoredSession(): Session | null {
  try {
    const raw = localStorage.getItem(SESSION_STORAGE_KEY);
    if (!raw) {
      return null;
    }
    const session = JSON.parse(raw) as Session;
    if (!session.token || !session.user || !(session.expiresAt > Date.now())) {
      localStorage.removeItem(SESSION_STORAGE_KEY);
      return null;
    }
    return session;
  } catch {
    localStorage.removeItem(SESSION_STORAGE_KEY);
    return null;
  }
}
