import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE } from '../../core/api';
import { Page, PageRequest, toParams } from '../../core/api/page';
import {
  Board,
  CreateTaskRequest,
  Task,
  TaskFilter,
  TaskStatus,
  UpdateTaskRequest,
} from './task.models';

/** Typed calls to the task endpoints. */
@Injectable({ providedIn: 'root' })
export class TaskService {
  private readonly http = inject(HttpClient);

  search(projectId: number, filter: TaskFilter, page: PageRequest): Observable<Page<Task>> {
    // Only "true" is a meaningful overdue filter; unchecked means "don't filter".
    const params = toParams({ ...filter, overdue: filter.overdue ? true : null, ...page });
    return this.http.get<Page<Task>>(`${API_BASE}/projects/${projectId}/tasks`, { params });
  }

  /** The board takes the text, priority and assignee filters; status is the columns themselves. */
  board(projectId: number, filter: TaskFilter): Observable<Board> {
    const params = toParams({
      search: filter.search,
      priority: filter.priority,
      assigneeId: filter.assigneeId,
    });
    return this.http.get<Board>(`${API_BASE}/projects/${projectId}/board`, { params });
  }

  create(projectId: number, request: CreateTaskRequest): Observable<Task> {
    return this.http.post<Task>(`${API_BASE}/projects/${projectId}/tasks`, request);
  }

  update(taskId: number, request: UpdateTaskRequest): Observable<Task> {
    return this.http.put<Task>(`${API_BASE}/tasks/${taskId}`, request);
  }

  changeStatus(taskId: number, status: TaskStatus, version: number): Observable<Task> {
    return this.http.patch<Task>(`${API_BASE}/tasks/${taskId}/status`, { status, version });
  }

  assign(taskId: number, assigneeId: number | null): Observable<Task> {
    return this.http.patch<Task>(`${API_BASE}/tasks/${taskId}/assignee`, { assigneeId });
  }

  delete(taskId: number): Observable<void> {
    return this.http.delete<void>(`${API_BASE}/tasks/${taskId}`);
  }
}
