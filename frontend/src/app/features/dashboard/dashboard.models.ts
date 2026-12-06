import { UserSummary } from '../projects/project.models';
import { TaskPriority, TaskStatus } from '../tasks/task.models';

/** Mirrors the backend's DashboardResponse. */
export interface Dashboard {
  myOpenTasks: number;
  myInProgress: number;
  myOverdue: number;
  dueThisWeek: number;
  myProjects: number;
  /** Only for Admins. */
  platform: { users: number; projects: number; tasks: number } | null;
}

export interface MemberWorkload {
  user: UserSummary;
  todo: number;
  inProgress: number;
  open: number;
  overdue: number;
}

/** Mirrors the backend's ProjectStatsResponse. Every status and priority key is always present. */
export interface ProjectStats {
  projectId: number;
  totalTasks: number;
  byStatus: Record<TaskStatus, number>;
  byPriority: Record<TaskPriority, number>;
  overdue: number;
  unassignedOpen: number;
  completionRate: number;
  completedLast7Days: number;
  workload: MemberWorkload[];
}
