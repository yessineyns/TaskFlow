import { PRIORITY_RANK, STATUSES, Task, TaskStatus } from '../task.models';

/** The board as the screen holds it: one list of cards per status. */
export type Columns = Record<TaskStatus, Task[]>;

export function emptyColumns(): Columns {
  return { TODO: [], IN_PROGRESS: [], DONE: [] };
}

/**
 * Same order as the backend's board: most urgent first, then earliest due date (no date last),
 * then oldest. Keeping it identical means a reload never reshuffles the cards.
 */
export function boardOrder(a: Task, b: Task): number {
  const byPriority = PRIORITY_RANK[b.priority] - PRIORITY_RANK[a.priority];
  if (byPriority !== 0) return byPriority;
  if (a.dueDate !== b.dueDate) {
    if (a.dueDate === null) return 1;
    if (b.dueDate === null) return -1;
    return a.dueDate < b.dueDate ? -1 : 1;
  }
  return a.createdAt.localeCompare(b.createdAt);
}

export function toColumns(columns: { status: TaskStatus; tasks: Task[] }[]): Columns {
  const result = emptyColumns();
  for (const column of columns) {
    result[column.status] = [...column.tasks];
  }
  return result;
}

export function findTask(columns: Columns, taskId: number): Task | undefined {
  return STATUSES.flatMap((s) => columns[s.value]).find((task) => task.id === taskId);
}

/**
 * Moves a card to another column right away (the "optimistic" part), putting it where the
 * server will sort it. Returns new arrays; the old state is kept intact for a rollback.
 */
export function moveTask(columns: Columns, taskId: number, to: TaskStatus): Columns {
  const task = findTask(columns, taskId);
  if (!task || task.status === to) {
    return columns;
  }
  const next = { ...columns };
  next[task.status] = columns[task.status].filter((t) => t.id !== taskId);
  next[to] = [...columns[to], { ...task, status: to }].sort(boardOrder);
  return next;
}

/** Puts the server's version of a task in place (new version number, completedAt, overdue flag). */
export function replaceTask(columns: Columns, updated: Task): Columns {
  const next = { ...columns };
  for (const status of STATUSES.map((s) => s.value)) {
    next[status] = columns[status].filter((t) => t.id !== updated.id);
  }
  next[updated.status] = [...next[updated.status], updated].sort(boardOrder);
  return next;
}
