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
