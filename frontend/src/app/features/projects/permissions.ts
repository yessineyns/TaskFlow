import { User } from '../../core/auth/auth.models';
import { Task } from '../tasks/task.models';
import { Project } from './project.models';

/**
 * The same rules as the backend's ProjectAccessPolicy and TaskAccessPolicy, used only to
 * decide which buttons to show. The server still checks every request.
 */
export function canManageProject(user: User | null, project: Project): boolean {
  return !!user && (user.role === 'ADMIN' || project.owner.id === user.id);
}

/** Edit details or delete: reporter, project owner, Admin. */
export function canEditTask(user: User | null, project: Project, task: Task): boolean {
  return !!user && (canManageProject(user, project) || task.reporter.id === user.id);
}

/** Change status: also the assignee. */
export function canMoveTask(user: User | null, project: Project, task: Task): boolean {
  return !!user && (canEditTask(user, project, task) || task.assignee?.id === user.id);
}

/** Assign or unassign: project owner, Admin. */
export function canAssignTask(user: User | null, project: Project): boolean {
  return canManageProject(user, project);
}
