import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { vi } from 'vitest';
import { environment } from '../environments/environment';

import { routes } from './app.routes';

describe('app routes', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()]
    });
  });

  // It was a placeholder whose Submit did nothing
  it('has no unfinished admin form; its old address goes to the conference list', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/admin-dashboard/form');

    expect(TestBed.inject(Router).url).toBe('/conference');
    expect(harness.fixture.nativeElement.querySelector('app-admin-form')).toBeNull();
  });

  // Authors land on their papers page, so that's where they usually click Registration from
  it('tells an author on their papers page why Registration is closed', async () => {
    localStorage.setItem('currentUser', JSON.stringify({ user_id: 8, role: 'Author' }));
    const http = TestBed.inject(HttpTestingController);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/paper-submission');
    http.match(() => true);

    const denied = TestBed.inject(Router).navigateByUrl('/registration-payment');
    const check = await vi.waitFor(() => http.expectOne(`${environment.apiUrl}/papers/user/8/has-accepted`), { timeout: 10_000 });
    check.flush(false);
    await denied;
    await harness.fixture.whenStable();
    http.match(() => true);
    harness.fixture.detectChanges();

    expect(TestBed.inject(Router).url).toBe('/paper-submission');
    expect((harness.fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent)
      .toContain('Registration and payment open once one of your papers is accepted.');
    localStorage.clear();
  }, 30_000); // loads the real papers page, which is slow while the whole suite runs
});
