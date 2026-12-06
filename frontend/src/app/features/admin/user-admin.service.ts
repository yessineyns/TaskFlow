import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../core/api';
import { Page, PageRequest, toParams } from '../../core/api/page';
import { Role, User } from '../../core/auth/auth.models';

export interface UserSearch {
  search?: string | null;
  role?: Role | null;
  enabled?: boolean | null;
}

/** Admin-only calls to /api/v1/users. */
@Injectable({ providedIn: 'root' })
export class UserAdminService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE}/users`;

  search(criteria: UserSearch, page: PageRequest): Observable<Page<User>> {
    return this.http.get<Page<User>>(this.url, { params: toParams({ ...criteria, ...page }) });
  }

  changeRole(userId: number, role: Role): Observable<User> {
    return this.http.patch<User>(`${this.url}/${userId}/role`, { role });
  }

  setEnabled(userId: number, enabled: boolean): Observable<User> {
    return this.http.patch<User>(`${this.url}/${userId}/status`, { enabled });
  }
}
