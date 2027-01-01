import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { AdminDashboard } from './admin-dashboard';
import { environment } from '../../environments/environment';
import { AuthService, User } from '../services/auth.service';

describe('AdminDashboard', () => {
  let component: AdminDashboard;
  let fixture: ComponentFixture<AdminDashboard>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AdminDashboard],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(AdminDashboard);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    vi.spyOn(TestBed.inject(AuthService), 'getCurrentUser').mockReturnValue({ user_id: 1, role: 'Admin' } as User);
    vi.spyOn(window, 'alert').mockImplementation(() => undefined);
    vi.spyOn(window, 'prompt').mockReturnValue(null);
    fixture.detectChanges();
  });

  afterEach(() => vi.restoreAllMocks());

  const page = () => fixture.nativeElement as HTMLElement;
  const button = (text: string) =>
    Array.from(page().querySelectorAll('button')).find(b => b.textContent?.trim() === text) as HTMLButtonElement;

  function showOneApplication() {
    httpMock.match(`${environment.apiUrl}/log-activities`).forEach(req => req.flush([]));
    httpMock.expectOne(`${environment.apiUrl}/reviewer-applications/pending`)
      .flush([{ application_id: 1, email: 'rev@test.com', first_name: 'Rev' }]);
    fixture.detectChanges();
  }

  const statValues = () =>
    Array.from(page().querySelectorAll('.stat-card')).map(card => ({
      label: card.querySelector('.stat-label')?.textContent?.trim(),
      value: card.querySelector('.stat-value')?.textContent?.trim()
    }));

  it('shows the real counts from the server on the stat cards', () => {
    httpMock.expectOne(`${environment.apiUrl}/admin/summary`)
      .flush({ users: 12, papers: 7, pendingReviews: 3, activeConferences: 2 });
    fixture.detectChanges();

    expect(statValues()).toEqual([
      { label: 'Total Users', value: '12' },
      { label: 'Total Papers', value: '7' },
      { label: 'Pending Reviews', value: '3' },
      { label: 'Active Conferences', value: '2' }
    ]);
    expect(page().querySelector('.stats-grid')?.textContent).not.toMatch(/%|this month|this week|new/);
  });

  it('shows a dash on the stat cards until the counts arrive, and if they fail', () => {
    expect(statValues().map(s => s.value)).toEqual(['—', '—', '—', '—']);

    httpMock.expectOne(`${environment.apiUrl}/admin/summary`)
      .flush({ message: 'Server error' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(statValues().map(s => s.value)).toEqual(['—', '—', '—', '—']);
  });

  it('lists the pending reviewer applications', () => {
    httpMock.match(`${environment.apiUrl}/log-activities`).forEach(req => req.flush([]));
    httpMock.expectOne(`${environment.apiUrl}/reviewer-applications/pending`)
      .flush([{ application_id: 1, email: 'rev@test.com', first_name: 'Rev' }]);

    expect(component.pendingApplications.length).toBe(1);
    expect(component.pendingApplications[0].email).toBe('rev@test.com');
  });

  it('shows the result of an approval on the page', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    showOneApplication();

    button('Approve').click();
    httpMock.expectOne(`${environment.apiUrl}/reviewer-applications/approve/1`).flush({ message: 'Rev is now a reviewer' });
    httpMock.expectOne(`${environment.apiUrl}/reviewer-applications/pending`).flush([]);
    fixture.detectChanges();

    expect(page().querySelector('[role="status"]')?.textContent).toContain('Rev is now a reviewer');
    expect(window.alert).not.toHaveBeenCalled();
  });

  it('asks for the rejection reason on the page and sends it', () => {
    showOneApplication();

    button('Reject').click();
    fixture.detectChanges();
    expect(window.prompt).not.toHaveBeenCalled();

    const reason = page().querySelector('textarea[name="rejectReason"]') as HTMLTextAreaElement;
    reason.value = 'Not enough reviewing experience';
    button('Confirm reject').click();

    const req = httpMock.expectOne(`${environment.apiUrl}/reviewer-applications/reject/1`);
    expect(req.request.body).toEqual({ reason: 'Not enough reviewing experience' });
    req.flush({ message: 'Application rejected' });
    httpMock.expectOne(`${environment.apiUrl}/reviewer-applications/pending`).flush([]);
    fixture.detectChanges();

    expect(page().querySelector('[role="status"]')?.textContent).toContain('Application rejected');
  });

  it("won't reject without a reason", () => {
    showOneApplication();

    button('Reject').click();
    fixture.detectChanges();
    button('Confirm reject').click();
    fixture.detectChanges();

    httpMock.expectNone(`${environment.apiUrl}/reviewer-applications/reject/1`);
    expect(page().querySelector('[role="alert"]')?.textContent).toContain('Please give a reason');
  });

  it('says on the page why an approval failed', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    showOneApplication();

    button('Approve').click();
    httpMock.expectOne(`${environment.apiUrl}/reviewer-applications/approve/1`)
      .flush({ message: 'Application already processed' }, { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();

    expect(page().querySelector('[role="alert"]')?.textContent).toContain('Application already processed');
    expect(window.alert).not.toHaveBeenCalled();
  });
});
