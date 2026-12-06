import { ADMIN, BOB, EVE, OLIVIA, PROJECT, task } from '../test-data';
import { canAssignTask, canEditTask, canManageProject, canMoveTask } from './permissions';

// The task is reported by Eve and assigned to Bob, in Olivia's project.
describe('permissions (mirror of the backend rules)', () => {
  const rocket = task();

  it('only the owner and Admins manage a project', () => {
    expect(canManageProject(OLIVIA, PROJECT)).toBe(true);
    expect(canManageProject(ADMIN, PROJECT)).toBe(true);
    expect(canManageProject(EVE, PROJECT)).toBe(false);
    expect(canManageProject(null, PROJECT)).toBe(false);
  });

  it('reporter, owner and Admin can edit a task; the assignee cannot', () => {
    expect(canEditTask(EVE, PROJECT, rocket)).toBe(true);
    expect(canEditTask(OLIVIA, PROJECT, rocket)).toBe(true);
    expect(canEditTask(ADMIN, PROJECT, rocket)).toBe(true);
    expect(canEditTask(BOB, PROJECT, rocket)).toBe(false);
  });

  it('the assignee can also move a task; other members cannot', () => {
    expect(canMoveTask(BOB, PROJECT, rocket)).toBe(true);
    expect(canMoveTask(EVE, PROJECT, rocket)).toBe(true);
    expect(canMoveTask(BOB, PROJECT, task({ assignee: null }))).toBe(false);
  });

  it('only the owner and Admins assign', () => {
    expect(canAssignTask(OLIVIA, PROJECT)).toBe(true);
    expect(canAssignTask(ADMIN, PROJECT)).toBe(true);
    expect(canAssignTask(EVE, PROJECT)).toBe(false);
  });
});
