import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { AdminService } from './admin.service';
import { ActivityLog, AdminSummary, ApplicationDecision, DashboardNotification, EmailLog, ReviewerApplication } from './admin.model';
import { AuthService } from '../services/auth.service';
import { environment } from '../../environments/environment';
import { serverMessage } from '../shared/server-message';
import { statusTone } from '../shared/status';

@Component({
  selector: 'app-admin-dashboard',
  templateUrl: './admin-dashboard.html',
  styleUrls: ['./admin-dashboard.css'],
  standalone: true,
  imports: [CommonModule, RouterModule],
  providers: [AdminService]
})
export class AdminDashboard implements OnInit {
  private adminService = inject(AdminService);
  private http = inject(HttpClient);
  private authService = inject(AuthService);

  /** Null until they arrive, or if they couldn't be loaded (then the matching error is set). */
  activityLogs: ActivityLog[] | null = null;
  activityLogsError = '';
  notifications: DashboardNotification[] | null = null;
  notificationsError = '';
  emailLogs: EmailLog[] | null = null;
  emailLogsError = '';
  pendingApplications: ReviewerApplication[] = [];
  /** Counts for the stat cards; null until they arrive, or if they couldn't be loaded. */
  summary: AdminSummary | null = null;

  /** What the last approve/reject did, or why it didn't happen. */
  message = '';
  errorMessage = '';
  /** The application whose reject form is open. */
  rejectingId: number | null = null;

  readonly tone = statusTone;

  ngOnInit(): void {
    this.loadSummary();
    this.loadActivityLogs();
    this.loadNotifications();
    this.loadEmailLogs();
    this.loadPendingApplications();
  }

  loadSummary(): void {
    this.adminService.getSummary().subscribe({
      next: (data) => this.summary = data,
      error: (error) => console.error('Error fetching dashboard counts:', error),
    });
  }

  loadActivityLogs(): void {
    this.adminService.getActivityLogs().subscribe({
      next: (data) => this.activityLogs = data,
      error: (error) => {
        console.error('Error fetching activity logs:', error);
        this.activityLogsError = "Couldn't load activity logs. Try refreshing the page.";
      },
    });
  }

  loadNotifications(): void {
    this.adminService.getNotifications().subscribe({
      next: (data) => this.notifications = data,
      error: (error) => {
        console.error('Error fetching notifications:', error);
        this.notificationsError = "Couldn't load notifications. Try refreshing the page.";
      },
    });
  }

  loadEmailLogs(): void {
    this.adminService.getEmailLogs().subscribe({
      next: (data) => this.emailLogs = data,
      error: (error) => {
        console.error('Error fetching email logs:', error);
        this.emailLogsError = "Couldn't load email logs. Try refreshing the page.";
      },
    });
  }

  loadPendingApplications(): void {
    this.http.get<ReviewerApplication[]>(`${environment.apiUrl}/reviewer-applications/pending`)
      .subscribe({
        next: (data) => {
          this.pendingApplications = data;
        },
        error: (err) => console.error('Error loading applications:', err)
      });
  }

  approveApplication(appId: number): void {
    if (!this.isLoggedIn()) return;

    // A real yes/no question, so it stays a browser confirm
    if (!confirm('Approve this reviewer application?')) return;

    this.http.post<ApplicationDecision>(
      `${environment.apiUrl}/reviewer-applications/approve/${appId}`,
      null,
    ).subscribe({
      next: (response) => this.decided(response),
      error: (err: HttpErrorResponse) => this.showError(serverMessage(err, 'Failed to approve'))
    });
  }

  /** Opens the reason form under the list of applications. */
  rejectApplication(appId: number): void {
    this.rejectingId = appId;
    this.message = '';
    this.errorMessage = '';
  }

  cancelReject(): void {
    this.rejectingId = null;
  }

  confirmReject(appId: number, reasonText: string): void {
    if (!this.isLoggedIn()) return;

    const reason = reasonText.trim();
    if (!reason) {
      this.showError('Please give a reason for rejecting the application');
      return;
    }

    this.http.post<ApplicationDecision>(
      `${environment.apiUrl}/reviewer-applications/reject/${appId}`,
      { reason },
    ).subscribe({
      next: (response) => this.decided(response),
      error: (err: HttpErrorResponse) => this.showError(serverMessage(err, 'Failed to reject'))
    });
  }

  private decided(response: ApplicationDecision): void {
    this.rejectingId = null;
    this.message = response.message;
    this.errorMessage = '';
    this.loadPendingApplications();
    // An approval creates the reviewer's account
    this.loadSummary();
  }

  private isLoggedIn(): boolean {
    if (this.authService.getCurrentUser()?.user_id) return true;
    this.showError('You must be logged in as admin');
    return false;
  }

  private showError(text: string): void {
    this.errorMessage = text;
    this.message = '';
  }
}
