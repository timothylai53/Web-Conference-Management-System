import { AssignmentStatus, PaperStatus, isStatus, statusLabel, statusTone } from './status';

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

describe('statusTone', () => {
  it('maps stored statuses to a tone', () => {
    for (const s of ['accepted', 'reviewed', 'paid', 'sent', 'ongoing', 'approved', 'accept']) expect(statusTone(s)).toBe('success');
    for (const s of ['under_review', 'pending', 'queued', 'minor_revision', 'major_revision']) expect(statusTone(s)).toBe('warning');
    for (const s of ['rejected', 'conflict', 'failed', 'cancelled', 'reject']) expect(statusTone(s)).toBe('danger');
    for (const s of ['submitted', 'upcoming']) expect(statusTone(s)).toBe('info');
    expect(statusTone('completed')).toBe('neutral');
  });

  it('ignores case and spaces', () => {
    expect(statusTone('Under Review')).toBe('warning');
    expect(statusTone('UNDER_REVIEW')).toBe('warning');
    expect(statusTone(' under-review ')).toBe('warning');
  });

  it('falls back to neutral', () => {
    expect(statusTone(null)).toBe('neutral');
    expect(statusTone(undefined)).toBe('neutral');
    expect(statusTone('')).toBe('neutral');
    expect(statusTone('archived')).toBe('neutral');
  });
});
