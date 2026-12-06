import { task } from '../../test-data';
import { boardOrder, emptyColumns, moveTask, replaceTask, toColumns } from './board-state';

describe('board state', () => {
  const low = task({ id: 1, priority: 'LOW' });
  const critical = task({ id: 2, priority: 'CRITICAL' });
  const highSoon = task({ id: 3, priority: 'HIGH', dueDate: '2026-12-10' });
  const highLater = task({ id: 4, priority: 'HIGH', dueDate: '2026-12-20' });
  const highNoDate = task({ id: 5, priority: 'HIGH', dueDate: null });

  it('sorts like the backend: priority, then due date (none last), then age', () => {
    const sorted = [low, highNoDate, highLater, critical, highSoon]
      .sort(boardOrder)
      .map((t) => t.id);
    expect(sorted).toEqual([2, 3, 4, 5, 1]);

    const older = task({ id: 6, createdAt: '2026-12-01T00:00:00Z' });
    const newer = task({ id: 7, createdAt: '2026-12-02T00:00:00Z' });
    expect([newer, older].sort(boardOrder).map((t) => t.id)).toEqual([6, 7]);
  });

  it('moves a card into its sorted place in the new column without touching the old state', () => {
    const before = toColumns([
      { status: 'TODO', tasks: [critical] },
      { status: 'IN_PROGRESS', tasks: [highSoon, low] },
      { status: 'DONE', tasks: [] },
    ]);

    const after = moveTask(before, critical.id, 'IN_PROGRESS');

    expect(after.TODO).toEqual([]);
    expect(after.IN_PROGRESS.map((t) => t.id)).toEqual([2, 3, 1]);
    expect(after.IN_PROGRESS[0].status).toBe('IN_PROGRESS');
    expect(before.TODO.map((t) => t.id)).toEqual([2]); // rollback copy is intact
  });

  it('ignores a move to the same column or of an unknown card', () => {
    const columns = { ...emptyColumns(), TODO: [low] };
    expect(moveTask(columns, low.id, 'TODO')).toBe(columns);
    expect(moveTask(columns, 999, 'DONE')).toBe(columns);
  });

  it('replaces a card with the server version wherever it is', () => {
    const columns = {
      ...emptyColumns(),
      IN_PROGRESS: [{ ...low, status: 'IN_PROGRESS' as const }],
    };
    const fromServer = {
      ...low,
      status: 'DONE' as const,
      version: 4,
      completedAt: '2026-12-06T12:00:00Z',
    };

    const next = replaceTask(columns, fromServer);

    expect(next.IN_PROGRESS).toEqual([]);
    expect(next.DONE).toEqual([fromServer]);
  });
});
