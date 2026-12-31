import { AssignmentStatus, PaperStatus, isStatus, statusLabel } from './status';

describe('status helpers', () => {
  it('uses the database values', () => {
    expect(PaperStatus.UNDER_REVIEW).toBe('under_review');
    expect(AssignmentStatus.REVIEWED).toBe('reviewed');
  });

  // Rows saved by older code may still say "Submitted" or "Under Review"
  it('matches a status whatever its spelling', () => {
    expect(isStatus('Submitted', PaperStatus.SUBMITTED)).toBe(true);
    expect(isStatus('Under Review', PaperStatus.UNDER_REVIEW)).toBe(true);
    expect(isStatus('accepted', PaperStatus.REJECTED)).toBe(false);
    expect(isStatus(undefined, PaperStatus.SUBMITTED)).toBe(false);
  });

  it('shows statuses as words', () => {
    expect(statusLabel('under_review')).toBe('Under Review');
    expect(statusLabel('minor_revision')).toBe('Minor Revision');
    expect(statusLabel('')).toBe('');
  });
});
