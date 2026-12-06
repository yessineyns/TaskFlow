import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormGroup } from '@angular/forms';
import { TaskFilter } from '../task.models';
import { FILTER_DEBOUNCE_MS, TaskFilters, toFilter } from './task-filters';

describe('TaskFilters', () => {
  let fixture: ComponentFixture<TaskFilters>;
  let emitted: TaskFilter[];
  // The form is protected (template-only); tests reach it the same way the template does.
  const form = () => (fixture.componentInstance as unknown as { form: FormGroup }).form;

  beforeEach(() => {
    vi.useFakeTimers();
    fixture = TestBed.createComponent(TaskFilters);
    emitted = [];
    fixture.componentInstance.filterChange.subscribe((value) => emitted.push(value));
    fixture.detectChanges();
  });

  afterEach(() => vi.useRealTimers());

  function type(text: string): void {
    const input = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>(
      'input[formControlName=search]',
    )!;
    input.value = text;
    input.dispatchEvent(new Event('input'));
  }

  it('waits for a pause in typing and emits once', () => {
    type('r');
    type('ro');
    type('rocket');
    vi.advanceTimersByTime(FILTER_DEBOUNCE_MS - 1);
    expect(emitted).toEqual([]);

    vi.advanceTimersByTime(1);
    expect(emitted).toEqual([{ search: 'rocket' }]);
  });

  it('sends only the filters that are set, with dates as yyyy-MM-dd', () => {
    form().patchValue({
      status: 'IN_PROGRESS',
      assigneeId: 3,
      dueFrom: new Date(2026, 11, 1),
      dueTo: new Date(2026, 11, 31),
      overdue: true,
    });
    vi.advanceTimersByTime(FILTER_DEBOUNCE_MS);

    expect(emitted.at(-1)).toEqual({
      status: 'IN_PROGRESS',
      assigneeId: 3,
      dueFrom: '2026-12-01',
      dueTo: '2026-12-31',
      overdue: true,
    });
  });

  it('does not emit the same filters twice', () => {
    type('rocket');
    vi.advanceTimersByTime(FILTER_DEBOUNCE_MS);
    type('rocket  ');
    vi.advanceTimersByTime(FILTER_DEBOUNCE_MS);

    expect(emitted).toHaveLength(1);
  });

  it('holds back a backwards date range and explains why', () => {
    form().patchValue({ dueFrom: new Date(2026, 11, 31), dueTo: new Date(2026, 11, 1) });
    vi.advanceTimersByTime(FILTER_DEBOUNCE_MS);
    fixture.detectChanges();

    expect(emitted).toEqual([]);
    expect(fixture.nativeElement.textContent).toContain(
      'The start date must be on or before the end date',
    );
  });

  it('clear filters resets everything and emits an empty filter', () => {
    type('rocket');
    vi.advanceTimersByTime(FILTER_DEBOUNCE_MS);
    fixture.detectChanges();

    (fixture.nativeElement as HTMLElement)
      .querySelectorAll('button')
      .forEach((button) => button.textContent?.includes('Clear filters') && button.click());
    vi.advanceTimersByTime(FILTER_DEBOUNCE_MS);

    expect(emitted.at(-1)).toEqual({});
  });

  it('toFilter drops empty values and trims the search', () => {
    expect(
      toFilter({
        search: '  ',
        status: null,
        priority: null,
        assigneeId: null,
        dueFrom: null,
        dueTo: null,
        overdue: false,
      }),
    ).toEqual({});
    expect(
      toFilter({
        search: ' a ',
        status: null,
        priority: 'HIGH',
        assigneeId: 0,
        dueFrom: null,
        dueTo: null,
        overdue: false,
      }),
    ).toEqual({ search: 'a', priority: 'HIGH', assigneeId: 0 });
  });
});
