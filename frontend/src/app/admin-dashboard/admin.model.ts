export interface ActivityLog {
  log_id: number;
  user_id: number;
  user?: string;  // Optional user name
  action: string;
  details: string;
  time?: string;  // Optional time field
  login_time: string;
  logout_time: string;
}

export interface DashboardNotification {
  icon: string;
  title: string;
  time: string;
}

export interface EmailLog {
  recipient_email: string;
  subject: string;
  status: string;
  delivered_at: string;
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
