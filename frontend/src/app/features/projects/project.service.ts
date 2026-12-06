import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../core/api';
import { Page, PageRequest, toParams } from '../../core/api/page';
import { Member, Project, ProjectRequest } from './project.models';

/** Typed calls to /api/v1/projects. */
@Injectable({ providedIn: 'root' })
export class ProjectService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE}/projects`;

  list(search: string, page: PageRequest): Observable<Page<Project>> {
    return this.http.get<Page<Project>>(this.url, { params: toParams({ search, ...page }) });
  }

  get(projectId: number): Observable<Project> {
    return this.http.get<Project>(`${this.url}/${projectId}`);
  }

  create(request: ProjectRequest): Observable<Project> {
    return this.http.post<Project>(this.url, request);
  }

  update(projectId: number, request: ProjectRequest): Observable<Project> {
    return this.http.put<Project>(`${this.url}/${projectId}`, request);
  }

  delete(projectId: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${projectId}`);
  }

  members(projectId: number): Observable<Member[]> {
    return this.http.get<Member[]>(`${this.url}/${projectId}/members`);
  }

  addMember(projectId: number, email: string): Observable<Member> {
    return this.http.post<Member>(`${this.url}/${projectId}/members`, { email });
  }

  removeMember(projectId: number, userId: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${projectId}/members/${userId}`);
  }
}
