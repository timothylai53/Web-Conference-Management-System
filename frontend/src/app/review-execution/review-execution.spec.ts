import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { routes } from '../app.routes';

describe('ReviewExecution', () => {
  beforeEach(() => {
    localStorage.setItem('currentUser', JSON.stringify({ user_id: 9, role: 'Reviewer' }));
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()]
    });
  });

  afterEach(() => localStorage.clear());

  it('opens the reviewer dashboard inside the review area', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/review-execution');

    const page = harness.routeNativeElement as HTMLElement;
    expect(harness.fixture.nativeElement.querySelector('app-review-execution app-reviewer-dashboard')).not.toBeNull();
    expect(page.textContent).toContain('Reviewer Dashboard');
  });

  it('shows the message the grading page sends back', async () => {
    const harness = await RouterTestingHarness.create();
    await TestBed.inject(Router).navigateByUrl('/review-execution/dashboard', { state: { message: 'Review submitted' } });
    harness.fixture.detectChanges();

    const status = (harness.fixture.nativeElement as HTMLElement).querySelector('app-reviewer-dashboard [role="status"]');
    expect(status?.textContent).toContain('Review submitted');
  });

  it('opens a paper discussion inside the review area', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/review-execution/discussion/3');

    expect(harness.fixture.nativeElement.querySelector('app-review-execution app-discussion')).not.toBeNull();
  });
});
