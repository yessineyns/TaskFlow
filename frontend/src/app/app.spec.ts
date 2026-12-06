import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { App } from './app';
import { HealthService } from './core/health/health.service';

describe('App', () => {
  async function render(status: 'UP' | 'DOWN') {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [{ provide: HealthService, useValue: { checkBackend: () => of(status) } }],
    }).compileComponents();

    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('shows the product name', async () => {
    const page = await render('UP');
    expect(page.querySelector('h1')?.textContent).toContain('TaskFlow');
  });

  it('shows the backend status', async () => {
    const page = await render('DOWN');
    expect(page.querySelector('.status')?.textContent).toContain('DOWN');
  });
});
