import { User } from '../core/auth/auth.models';
import { Member, Project } from './projects/project.models';
import { Task } from './tasks/task.models';

/** Fixtures for project and task tests: Olivia owns the project, Eve and Bob are members. */
export const OLIVIA: User = {
  id: 1,
  email: 'olivia@example.com',
  firstName: 'Olivia',
  lastName: 'Owner',
  role: 'MANAGER',
  enabled: true,
  createdAt: '2026-12-01T10:00:00Z',
};
export const EVE: User = {
  ...OLIVIA,
  id: 2,
  email: 'eve@example.com',
  firstName: 'Eve',
  lastName: 'Member',
  role: 'EMPLOYEE',
};
export const BOB: User = {
  ...OLIVIA,
  id: 3,
  email: 'bob@example.com',
  firstName: 'Bob',
  lastName: 'Member',
  role: 'EMPLOYEE',
};
export const ADMIN: User = {
  ...OLIVIA,
  id: 9,
  email: 'admin@example.com',
  firstName: 'Ada',
  lastName: 'Admin',
  role: 'ADMIN',
};

const summary = (user: User) => ({
  id: user.id,
  email: user.email,
  firstName: user.firstName,
  lastName: user.lastName,
});

export const PROJECT: Project = {
  id: 10,
  name: 'Apollo',
  description: 'Moon landing',
  owner: summary(OLIVIA),
  memberCount: 3,
  createdAt: '2026-12-01T10:00:00Z',
  updatedAt: '2026-12-01T10:00:00Z',
};

export const MEMBERS: Member[] = [OLIVIA, EVE, BOB].map((user) => ({
  userId: user.id,
  email: user.email,
  firstName: user.firstName,
  lastName: user.lastName,
  role: user.role,
  owner: user.id === OLIVIA.id,
  joinedAt: '2026-12-01T10:00:00Z',
}));

export function task(overrides: Partial<Task> = {}): Task {
  return {
    id: 100,
    projectId: PROJECT.id,
    title: 'Build rocket',
    description: null,
    status: 'TODO',
    priority: 'MEDIUM',
    dueDate: null,
    overdue: false,
    assignee: summary(BOB),
    reporter: summary(EVE),
    completedAt: null,
    version: 3,
    createdAt: '2026-12-02T10:00:00Z',
    updatedAt: '2026-12-02T10:00:00Z',
    ...overrides,
  };
}
