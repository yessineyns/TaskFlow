import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, of } from 'rxjs';

export type BackendStatus = 'UP' | 'DOWN';

/**
 * Asks the Spring Boot health endpoint whether the backend is reachable.
 * The URL is relative: in development the Angular dev server proxies it to
 * localhost:8080 (proxy.conf.json); in Docker, nginx does the same job.
 */
@Injectable({ providedIn: 'root' })
export class HealthService {
  private readonly http = inject(HttpClient);

  checkBackend(): Observable<BackendStatus> {
    return this.http.get<{ status: string }>('/actuator/health').pipe(
      map((response) => (response.status === 'UP' ? 'UP' : 'DOWN')),
      catchError(() => of<BackendStatus>('DOWN')),
    );
  }
}
