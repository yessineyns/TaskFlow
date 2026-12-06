import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Subject } from 'rxjs';
import { User } from '../../../core/auth/auth.models';
import { AuthService } from '../../../core/auth/auth.service';
import { TEST_USER } from '../../../core/auth/test-data';
import { PASSWORD_PATTERN, Register } from './register';

describe('Register', () => {
  let fixture: ComponentFixture<Register>;
  let page: HTMLElement;
  let response: Subject<User>;
  const register = vi.fn();

  beforeEach(async () => {
    response = new Subject<User>();
    register.mockReset().mockReturnValue(response);
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthService, useValue: { register } }],
    });
    fixture = TestBed.createComponent(Register);
    page = fixture.nativeElement;
    await fixture.whenStable();
  });

  async function fill(values: Record<string, string>): Promise<void> {
    for (const [name, value] of Object.entries(values)) {
      const input = page.querySelector<HTMLInputElement>(`input[formControlName=${name}]`)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
      input.dispatchEvent(new Event('blur'));
    }
    page.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  const valid = {
    firstName: 'Eve',
    lastName: 'Martin',
    email: 'eve@example.com',
    password: 'Secret123',
    confirmPassword: 'Secret123',
  };

  it('uses the same password rule as the backend', () => {
    expect(PASSWORD_PATTERN.test('Secret123')).toBe(true);
    expect(PASSWORD_PATTERN.test('short1')).toBe(false);
    expect(PASSWORD_PATTERN.test('lettersonly')).toBe(false);
    expect(PASSWORD_PATTERN.test('12345678')).toBe(false);
    expect(PASSWORD_PATTERN.test('a1'.repeat(37))).toBe(false); // 74 characters
  });

  it('refuses mismatched passwords without calling the server', async () => {
    await fill({ ...valid, confirmPassword: 'Different1' });

    expect(register).not.toHaveBeenCalled();
    expect(page.textContent).toContain('The passwords do not match');
  });

  it('sends everything except the confirmation and signs the user in', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    await fill(valid);
    expect(register).toHaveBeenCalledWith({
      firstName: 'Eve',
      lastName: 'Martin',
      email: 'eve@example.com',
      password: 'Secret123',
    });

    response.next(TEST_USER);
    expect(navigate).toHaveBeenCalledWith('/dashboard');
  });

  it('shows a taken email next to the email field', async () => {
    await fill(valid);
    response.error(
      new HttpErrorResponse({ status: 409, error: { detail: 'Email is already registered' } }),
    );
    await fixture.whenStable();

    expect(page.querySelector('mat-error')?.textContent).toContain('Email is already registered');
  });

  it('shows server field errors on the matching fields', async () => {
    await fill(valid);
    response.error(
      new HttpErrorResponse({
        status: 400,
        error: {
          detail: 'Validation failed',
          errors: [{ field: 'lastName', message: 'size must be at most 100' }],
        },
      }),
    );
    await fixture.whenStable();

    expect(page.textContent).toContain('size must be at most 100');
    expect(page.querySelector('[role=alert]')).toBeNull();
  });
});
