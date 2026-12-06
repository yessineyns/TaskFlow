import { safeReturnUrl } from './return-url';

describe('safeReturnUrl', () => {
  it('keeps paths inside the app', () => {
    expect(safeReturnUrl('/projects/3?tab=board')).toBe('/projects/3?tab=board');
  });

  it.each([
    undefined,
    null,
    '',
    'https://evil.example',
    '//evil.example',
    '/\\evil.example',
    'projects',
  ])('falls back to the dashboard for %s', (value) => {
    expect(safeReturnUrl(value)).toBe('/dashboard');
  });
});
