import { fromIsoDate, toIsoDate } from './dates';

describe('date helpers', () => {
  it('formats a local date as yyyy-MM-dd without shifting the day', () => {
    expect(toIsoDate(new Date(2026, 0, 5, 23, 59))).toBe('2026-01-05');
    expect(toIsoDate(null)).toBeNull();
  });

  it('parses yyyy-MM-dd into local midnight', () => {
    const date = fromIsoDate('2026-12-31')!;
    expect([date.getFullYear(), date.getMonth(), date.getDate(), date.getHours()]).toEqual([
      2026, 11, 31, 0,
    ]);
    expect(fromIsoDate(null)).toBeNull();
  });
});
