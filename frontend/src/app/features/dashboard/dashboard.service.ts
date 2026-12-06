import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map } from 'rxjs';
import { API_BASE } from '../../core/api';
import { Page, toParams } from '../../core/api/page';
import { Task, TaskStatus } from '../tasks/task.models';
import { Dashboard, ProjectStats } from './dashboard.models';

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);

  dashboard(): Observable<Dashboard> {
    return this.http.get<Dashboard>(`${API_BASE}/dashboard`);
  }

  projectStats(projectId: number): Observable<ProjectStats> {
    return this.http.get<ProjectStats>(`${API_BASE}/projects/${projectId}/stats`);
  }

  /** My unfinished tasks, soonest due first (tasks without a due date last). */
  myOpenTasks(limit: number): Observable<Task[]> {
    const page = (status: TaskStatus) =>
      this.http
        .get<Page<Task>>(`${API_BASE}/tasks/mine`, {
          params: toParams({ status, size: limit, sort: 'dueDate,asc' }),
        })
        .pipe(map((result) => result.content));
    return forkJoin([page('IN_PROGRESS'), page('TODO')]).pipe(
      map(([inProgress, todo]) => [...inProgress, ...todo].sort(byDueDate).slice(0, limit)),
    );
  }
}

function byDueDate(a: Task, b: Task): number {
  if (a.dueDate === b.dueDate) return 0;
  if (a.dueDate === null) return 1;
  if (b.dueDate === null) return -1;
  return a.dueDate < b.dueDate ? -1 : 1;
}
