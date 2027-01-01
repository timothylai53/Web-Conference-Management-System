import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { HomeRedirectComponent } from './home-redirect.component';

describe('HomeRedirectComponent', () => {
  afterEach(() => {
    localStorage.clear();
    TestBed.resetTestingModule();
  });

  function landingFor(role: string | null): unknown {
    localStorage.clear();
    if (role) {
      localStorage.setItem('currentUser', JSON.stringify({ user_id: 1, role }));
    }
    TestBed.configureTestingModule({
      imports: [HomeRedirectComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    TestBed.createComponent(HomeRedirectComponent).detectChanges();
    const target = navigate.mock.calls[0]?.[0];
    TestBed.resetTestingModule();
    return target;
  }

  it('sends each role to its starting page', () => {
    expect(landingFor(null)).toEqual(['/auth']);
    expect(landingFor('Author')).toEqual(['/paper-submission']);
    expect(landingFor('Reviewer')).toEqual(['/review-execution']);
    expect(landingFor('Chair')).toEqual(['/conference']);
    expect(landingFor('Admin')).toEqual(['/conference']);
  });
});
