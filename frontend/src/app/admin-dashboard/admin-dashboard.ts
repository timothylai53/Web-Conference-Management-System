import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { AdminService } from './admin.service';
import { ActivityLog, ApplicationDecision, DashboardNotification, EmailLog, ReviewerApplication } from './admin.model';
import { AuthService } from '../services/auth.service';
import { environment } from '../../environments/environment';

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
    const currentUser = this.authService.getCurrentUser();
    if (!currentUser || !currentUser.user_id) {
      alert('You must be logged in as admin');
      return;
    }

    if (!confirm('Approve this reviewer application?')) return;

    this.http.post<ApplicationDecision>(
      `${environment.apiUrl}/reviewer-applications/approve/${appId}`,
      null,
    ).subscribe({
      next: (response) => {
        alert(response.message);
        this.loadPendingApplications();
      },
      error: (err) => {
        alert('Error: ' + (err.error?.message || 'Failed to approve'));
      }
    });
  }

  rejectApplication(appId: number): void {
    const currentUser = this.authService.getCurrentUser();
    if (!currentUser || !currentUser.user_id) {
      alert('You must be logged in as admin');
      return;
    }

    const reason = prompt('Enter rejection reason:');
    if (!reason) return;

    this.http.post<ApplicationDecision>(
      `${environment.apiUrl}/reviewer-applications/reject/${appId}`,
      { reason },
    ).subscribe({
      next: (response) => {
        alert(response.message);
        this.loadPendingApplications();
      },
      error: (err) => {
        alert('Error: ' + (err.error?.message || 'Failed to reject'));
      }
    });
  }
}
