import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Subject } from 'rxjs';
import { User } from '../../../core/auth/auth.models';
import { AuthService } from '../../../core/auth/auth.service';
import { TEST_USER } from '../../../core/auth/test-data';
import { Login } from './login';

describe('Login', () => {
  let fixture: ComponentFixture<Login>;
  let page: HTMLElement;
  let response: Subject<User>;
  const login = vi.fn();

  beforeEach(async () => {
    response = new Subject<User>();
    login.mockReset().mockReturnValue(response);
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthService, useValue: { login } }],
    });
    fixture = TestBed.createComponent(Login);
    page = fixture.nativeElement;
    await fixture.whenStable();
  });

  async function fill(email: string, password: string): Promise<void> {
    type(page.querySelector('input[formControlName=email]')!, email);
    type(page.querySelector('input[formControlName=password]')!, password);
    page.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('does not call the server while the form is invalid', async () => {
    await fill('not-an-email', '');

    expect(login).not.toHaveBeenCalled();
    expect(page.textContent).toContain('Enter a valid email address');
    expect(page.textContent).toContain('Password is required');
  });

  it('signs in and goes to the page the user wanted', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture.componentRef.setInput('returnUrl', '/projects');

    await fill('eve@example.com', 'Secret123');
    expect(login).toHaveBeenCalledWith({ email: 'eve@example.com', password: 'Secret123' });

    response.next(TEST_USER);
    expect(navigate).toHaveBeenCalledWith('/projects');
  });

  it('shows the server message when the credentials are wrong', async () => {
    await fill('eve@example.com', 'wrong');
    response.error(
      new HttpErrorResponse({ status: 401, error: { detail: 'Invalid email or password' } }),
    );
    await fixture.whenStable();

    expect(page.querySelector('[role=alert]')?.textContent).toContain('Invalid email or password');
    expect(page.querySelector<HTMLButtonElement>('button[type=submit]')!.disabled).toBe(false);
  });

  it('explains why the user was sent back to login', async () => {
    fixture.componentRef.setInput('expired', 'true');
    await fixture.whenStable();

    expect(page.textContent).toContain('Your session has ended');
  });
});

function type(input: HTMLInputElement, value: string): void {
  input.value = value;
  input.dispatchEvent(new Event('input'));
  input.dispatchEvent(new Event('blur'));
}
