import { UserSummary } from '../projects/project.models';

export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'DONE';
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export const STATUSES: { value: TaskStatus; label: string }[] = [
  { value: 'TODO', label: 'To Do' },
  { value: 'IN_PROGRESS', label: 'In Progress' },
  { value: 'DONE', label: 'Done' },
];

export const PRIORITIES: { value: TaskPriority; label: string }[] = [
  { value: 'LOW', label: 'Low' },
  { value: 'MEDIUM', label: 'Medium' },
  { value: 'HIGH', label: 'High' },
  { value: 'CRITICAL', label: 'Critical' },
];

export function statusLabel(status: TaskStatus): string {
  return STATUSES.find((s) => s.value === status)?.label ?? status;
}

export function priorityLabel(priority: TaskPriority): string {
  return PRIORITIES.find((p) => p.value === priority)?.label ?? priority;
}

/** Mirrors the backend's TaskResponse. */
export interface Task {
  id: number;
  projectId: number;
  title: string;
  description: string | null;
  status: TaskStatus;
  priority: TaskPriority;
  dueDate: string | null;
  overdue: boolean;
  assignee: UserSummary | null;
  reporter: UserSummary;
  completedAt: string | null;
  version: number;
  createdAt: string;
  updatedAt: string;
}

/** Every filter is optional; only the ones set are sent. */
export interface TaskFilter {
  search?: string | null;
  status?: TaskStatus | null;
  priority?: TaskPriority | null;
  assigneeId?: number | null;
  dueFrom?: string | null;
  dueTo?: string | null;
  overdue?: boolean | null;
}

export interface CreateTaskRequest {
  title: string;
  description: string | null;
  priority: TaskPriority;
  dueDate: string | null;
  assigneeId: number | null;
}

export interface UpdateTaskRequest {
  title: string;
  description: string | null;
  priority: TaskPriority;
  dueDate: string | null;
  version: number;
}
