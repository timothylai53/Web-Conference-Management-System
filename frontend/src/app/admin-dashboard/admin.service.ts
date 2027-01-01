import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ActivityLog, AdminSummary, DashboardNotification, EmailLog } from './admin.model';
import { environment } from '../../environments/environment';

@Injectable({
  providedIn: 'root',
})
export class AdminService {
  private http = inject(HttpClient);

  private apiUrl = `${environment.apiUrl}/log-activities`;

  // Counts for the dashboard's stat cards
  getSummary(): Observable<AdminSummary> {
    return this.http.get<AdminSummary>(`${environment.apiUrl}/admin/summary`);
  }

  // Notifications sent to users, newest first
  getNotifications(): Observable<DashboardNotification[]> {
    return this.http.get<DashboardNotification[]>(`${environment.apiUrl}/notifications`);
  }

  // Emails the system sent, newest first
  getEmailLogs(): Observable<EmailLog[]> {
    return this.http.get<EmailLog[]>(`${environment.apiUrl}/email-logs`);
  }

  // Get all activity logs
  getActivityLogs(): Observable<ActivityLog[]> {
    return this.http.get<ActivityLog[]>(this.apiUrl);  // Fetch all activity logs
  }

  // Get a single activity log by ID
  getActivityLogById(id: number): Observable<ActivityLog> {
    return this.http.get<ActivityLog>(`${this.apiUrl}/${id}`);  // Fetch a specific activity log by ID
  }

  // Create a new activity log
  createActivityLog(activityLog: ActivityLog): Observable<ActivityLog> {
    return this.http.post<ActivityLog>(this.apiUrl, activityLog);  // Create a new activity log
  }

  // Update an existing activity log
  updateActivityLog(id: number, activityLog: ActivityLog): Observable<ActivityLog> {
    return this.http.put<ActivityLog>(`${this.apiUrl}/${id}`, activityLog);  // Update an existing activity log by ID
  }

  // Delete an activity log
  deleteActivityLog(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);  // Delete an activity log by ID
  }
}
