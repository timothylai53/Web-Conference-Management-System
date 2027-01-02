// Status values exactly as the database ENUMs store them
// (backend/src/main/resources/sql/01-cms_create.sql, backend model/Status.java).

export const PaperStatus = {
  SUBMITTED: 'submitted',
  UNDER_REVIEW: 'under_review',
  ACCEPTED: 'accepted',
  REJECTED: 'rejected'
} as const;

export const AssignmentStatus = {
  PENDING: 'pending',
  REVIEWED: 'reviewed',
  CONFLICT: 'conflict'
} as const;

export const Recommendation = {
  ACCEPT: 'accept',
  MINOR_REVISION: 'minor_revision',
  MAJOR_REVISION: 'major_revision',
  REJECT: 'reject'
} as const;

function normalise(value: string | null | undefined): string {
  return (value ?? '').trim().toLowerCase().replace(/[\s-]+/g, '_');
}

/** True when `value` is `status`, ignoring case and spaces vs underscores. */
export function isStatus(value: string | null | undefined, status: string): boolean {
  return value != null && normalise(value) === status;
}

/** 'under_review' -> 'Under Review' */
export function statusLabel(value: string | null | undefined): string {
  return normalise(value)
    .split('_')
    .filter(word => word.length > 0)
    .map(word => word[0].toUpperCase() + word.slice(1))
    .join(' ');
}

/** The colour family a status badge uses (the `.ui-badge-*` classes in styles.css). */
export type Tone = 'success' | 'warning' | 'danger' | 'info' | 'neutral';

const TONES: Record<string, Tone> = {
  accepted: 'success', reviewed: 'success', paid: 'success', sent: 'success',
  ongoing: 'success', approved: 'success', accept: 'success',
  under_review: 'warning', pending: 'warning', queued: 'warning',
  minor_revision: 'warning', major_revision: 'warning',
  rejected: 'danger', conflict: 'danger', failed: 'danger', cancelled: 'danger', reject: 'danger',
  submitted: 'info', upcoming: 'info'
};

/** 'Under Review' -> 'warning'; anything unknown (or completed) is 'neutral' */
export function statusTone(value: string | null | undefined): Tone {
  return TONES[normalise(value)] ?? 'neutral';
}
