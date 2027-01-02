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

  const notificationsPanel = () => page().querySelector('.notifications-panel') as HTMLElement;
  const emailLogsPanel = () => page().querySelector('.email-logs-panel') as HTMLElement;
  const emailRows = () =>
    Array.from(emailLogsPanel().querySelectorAll('tbody tr')).map(row =>
      Array.from(row.querySelectorAll('td')).map(td => td.textContent?.trim()));

  it('lists the notifications the server sends, in its order', () => {
    httpMock.expectOne(`${environment.apiUrl}/notifications`).flush([
      { notification_id: 2, user_id: 4, message: 'Paper submission deadline extended.', type: 'email', is_read: false, sent_at: '2026-05-03T09:00:00.000+00:00' },
      { notification_id: 1, user_id: 3, message: 'Your paper has been reviewed.', type: 'system', is_read: true, sent_at: '2026-05-01T09:00:00.000+00:00' }
    ]);
    fixture.detectChanges();

    const items = Array.from(notificationsPanel().querySelectorAll('.notification'));
    expect(items.map(n => n.querySelector('strong')?.textContent?.trim()))
      .toEqual(['Paper submission deadline extended.', 'Your paper has been reviewed.']);
    expect(items[0].textContent).toContain('email');
    expect(items[0].textContent).toContain('May 3, 2026');
    expect(items[0].textContent).toContain('Unread');
    expect(items[1].textContent).not.toContain('Unread');
    expect(notificationsPanel().textContent).not.toContain('No notifications yet');
  });

  it('says there are no notifications only once the server has answered with none', () => {
    expect(notificationsPanel().textContent).not.toContain('No notifications yet');

    httpMock.expectOne(`${environment.apiUrl}/notifications`).flush([]);
    fixture.detectChanges();

    expect(notificationsPanel().querySelectorAll('.notification').length).toBe(0);
    expect(notificationsPanel().textContent).toContain('No notifications yet');
  });

  it("says so when the notifications couldn't be loaded", () => {
    httpMock.expectOne(`${environment.apiUrl}/notifications`)
      .flush({ message: 'Server error' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(notificationsPanel().querySelector('.form-error')?.textContent).toContain("Couldn't load notifications");
    expect(notificationsPanel().textContent).not.toContain('No notifications yet');
  });

  it('lists the email logs the server sends, without blank filler rows', () => {
    httpMock.expectOne(`${environment.apiUrl}/email-logs`).flush([
      { email_id: 2, recipient_id: 4, recipient_email: 'author2@cms.com', subject: 'Deadline Update', body: 'Extended.', status: 'failed', sent_by: 1, sent_at: '2026-05-02T09:00:00.000+00:00', delivered_at: null },
      { email_id: 1, recipient_id: 3, recipient_email: 'author1@cms.com', subject: 'Paper Review Completed', body: 'Ready.', status: 'sent', sent_by: 1, sent_at: '2026-05-01T09:00:00.000+00:00', delivered_at: '2026-05-01T09:05:00.000+00:00' }
    ]);
    fixture.detectChanges();

    const rows = emailRows();
    expect(rows.length).toBe(2);
    expect(rows[0].slice(0, 3)).toEqual(['author2@cms.com', 'Deadline Update', 'Failed']);
    expect(rows[0][3]).toContain('May 2, 2026');
    expect(rows[0][4]).toBe('—');
    expect(rows[1].slice(0, 3)).toEqual(['author1@cms.com', 'Paper Review Completed', 'Sent']);
    expect(rows[1][4]).toContain('May 1, 2026');
    expect(emailLogsPanel().querySelector('.email-failed')?.textContent?.trim()).toBe('Failed');
    expect(emailLogsPanel().querySelector('.email-sent')?.textContent?.trim()).toBe('Sent');
  });

  it('says there are no emails yet once the server has answered with none', () => {
    httpMock.expectOne(`${environment.apiUrl}/email-logs`).flush([]);
    fixture.detectChanges();

    expect(emailRows()).toEqual([['No emails logged yet.']]);
  });

  it("says so when the email logs couldn't be loaded", () => {
    httpMock.expectOne(`${environment.apiUrl}/email-logs`)
      .flush({ message: 'Server error' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(emailLogsPanel().querySelector('.form-error')?.textContent).toContain("Couldn't load email logs");
    expect(emailRows()).toEqual([]);
  });

  const activityPanel = () => page().querySelector('.activity-logs-panel') as HTMLElement;
  const activityHeaders = () =>
    Array.from(activityPanel().querySelectorAll('thead th')).map(th => th.textContent?.trim());
  const activityRows = () =>
    Array.from(activityPanel().querySelectorAll('tbody tr')).map(row =>
      Array.from(row.querySelectorAll('td')).map(td => td.textContent?.trim()));

  it('lists the activity logs the server sends, with who and when, without blank filler rows', () => {
    httpMock.expectOne(`${environment.apiUrl}/log-activities`).flush([
      { log_id: 4, user_id: 1, action: 'login', details: 'Admin accessed system settings', login_time: '2025-05-03T09:00:00.000+00:00', logout_time: '2025-05-03T09:45:00.000+00:00' },
      { log_id: 2, user_id: null, action: 'submit_paper', details: 'Submitted "Smart City Traffic Optimization"', login_time: '2025-05-01T09:00:00.000+00:00', logout_time: null }
    ]);
    fixture.detectChanges();

    expect(activityHeaders()).toEqual(['User ID', 'Action', 'Details', 'Time']);
    const rows = activityRows();
    expect(rows.length).toBe(2);
    expect(rows[0].slice(0, 3)).toEqual(['1', 'login', 'Admin accessed system settings']);
    expect(rows[0][3]).toContain('May 3, 2025');
    expect(rows[1].slice(0, 3)).toEqual(['—', 'submit_paper', 'Submitted "Smart City Traffic Optimization"']);
    expect(rows[1][3]).toContain('May 1, 2025');
  });

  it('says there is no activity only once the server has answered with none', () => {
    expect(activityRows()).toEqual([]);

    httpMock.expectOne(`${environment.apiUrl}/log-activities`).flush([]);
    fixture.detectChanges();

    expect(activityRows()).toEqual([['No activity yet.']]);
  });

  it("says so when the activity logs couldn't be loaded", () => {
    httpMock.expectOne(`${environment.apiUrl}/log-activities`)
      .flush({ message: 'Server error' }, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(activityPanel().querySelector('.form-error')?.textContent).toContain("Couldn't load activity logs");
    expect(activityRows()).toEqual([]);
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

  // Approving creates the reviewer's account, but Total Users kept the old number
  it('counts the new reviewer on the stat cards after an approval', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    httpMock.expectOne(`${environment.apiUrl}/admin/summary`)
      .flush({ users: 12, papers: 7, pendingReviews: 3, activeConferences: 2 });
    showOneApplication();

    button('Approve').click();
    httpMock.expectOne(`${environment.apiUrl}/reviewer-applications/approve/1`).flush({ message: 'Rev is now a reviewer' });
    httpMock.expectOne(`${environment.apiUrl}/reviewer-applications/pending`).flush([]);
    httpMock.expectOne(`${environment.apiUrl}/admin/summary`)
      .flush({ users: 13, papers: 7, pendingReviews: 3, activeConferences: 2 });
    fixture.detectChanges();

    expect(statValues()[0]).toEqual({ label: 'Total Users', value: '13' });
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
