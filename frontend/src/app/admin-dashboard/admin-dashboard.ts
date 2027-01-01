import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { AdminService } from './admin.service';
import { ActivityLog, ApplicationDecision, DashboardNotification, EmailLog, ReviewerApplication } from './admin.model';
import { AuthService } from '../services/auth.service';
import { environment } from '../../environments/environment';
import { serverMessage } from '../shared/server-message';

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

  activityLogs: ActivityLog[] = [];
  notifications: DashboardNotification[] = [];
  emailLogs: EmailLog[] = [];
  pendingApplications: ReviewerApplication[] = [];
  isLoading = true;

  /** What the last approve/reject did, or why it didn't happen. */
  message = '';
  errorMessage = '';
  /** The application whose reject form is open. */
  rejectingId: number | null = null;

  ngOnInit(): void {
    this.loadActivityLogs();
    this.loadPendingApplications();
  }

  loadActivityLogs(): void {
    this.adminService.getActivityLogs().subscribe({
      next: (data) => {
        this.activityLogs = data;
        this.isLoading = false;
      },
      error: (error) => {
        console.error('Error fetching activity logs:', error);
        this.isLoading = false;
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
