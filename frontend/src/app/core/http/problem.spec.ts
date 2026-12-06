import { HttpErrorResponse } from '@angular/common/http';
import { FormControl, FormGroup } from '@angular/forms';
import { applyFieldErrors, errorMessage } from './problem';

describe('problem helpers', () => {
  const problem = (status: number, body: object) => new HttpErrorResponse({ status, error: body });

  it('uses the server detail as the message', () => {
    expect(
      errorMessage(problem(401, { title: 'Unauthorized', detail: 'Invalid email or password' })),
    ).toBe('Invalid email or password');
  });

  it('falls back to the title, then to a generic message', () => {
    expect(errorMessage(problem(500, { title: 'Internal Server Error' }))).toBe(
      'Internal Server Error',
    );
    expect(errorMessage(new Error('boom'))).toBe('Something went wrong. Please try again.');
  });

  it('explains when the server cannot be reached', () => {
    expect(errorMessage(new HttpErrorResponse({ status: 0 }))).toContain('Cannot reach the server');
  });

  it('puts field errors on the matching controls', () => {
    const form = new FormGroup({ email: new FormControl(''), password: new FormControl('') });
    const error = problem(400, {
      errors: [
        { field: 'email', message: 'must be a well-formed email address' },
        { field: 'unknown', message: 'ignored' },
      ],
    });

    expect(applyFieldErrors(form, error)).toBe(true);
    expect(form.controls.email.getError('server')).toBe('must be a well-formed email address');
    expect(form.controls.email.touched).toBe(true);
    expect(form.controls.password.valid).toBe(true);
  });

  it('reports when there were no field errors to place', () => {
    const form = new FormGroup({ email: new FormControl('') });
    expect(applyFieldErrors(form, problem(409, { detail: 'Conflict' }))).toBe(false);
  });
});
