/** Something a user did (`/api/log-activities`, newest first); login_time is when it happened. */
export interface ActivityLog {
  log_id: number;
  user_id: number | null;
  action: string | null;
  details: string | null;
  login_time: string | null;
  logout_time: string | null;
}

/** A notification sent to a user (`/api/notifications`, newest first). */
export interface DashboardNotification {
  notification_id: number;
  user_id: number | null;
  message: string;
  type: 'email' | 'system' | null;
  is_read: boolean | null;
  sent_at: string | null;
}

/** An email the system sent, or tried to (`/api/email-logs`, newest first). */
export interface EmailLog {
  email_id: number;
  recipient_id: number | null;
  recipient_email: string;
  subject: string;
  body: string | null;
  status: 'sent' | 'failed' | 'queued' | null;
  sent_by: number | null;
  sent_at: string | null;
  delivered_at: string | null;
}

/** A pending reviewer application (`/api/reviewer-applications/pending`). */
export interface ReviewerApplication {
  application_id: number;
  first_name: string;
  last_name: string;
  email: string;
  expertise_area: string;
  affiliation?: string;
  country?: string;
  max_papers?: number;
  bio?: string;
  submitted_at?: string;
}

/** What approving or rejecting an application answers. */
export interface ApplicationDecision {
  message: string;
}

/** The counts on the stat cards (`/api/admin/summary`). */
export interface AdminSummary {
  users: number;
  papers: number;
  pendingReviews: number;
  activeConferences: number;
}
