import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { ReviewSetupComponent } from './review-setup.component';
import { environment } from '../../environments/environment';

describe('ReviewSetupComponent', () => {
  let component: ReviewSetupComponent;
  let fixture: ComponentFixture<ReviewSetupComponent>;
  let httpMock: HttpTestingController;
  const api = environment.apiUrl;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ReviewSetupComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(ReviewSetupComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    vi.spyOn(window, 'alert').mockImplementation(() => undefined);
    fixture.detectChanges();

    // Reviewer 2 can take 2 papers and already has paper 1; reviewer 3 has room
    httpMock.expectOne(`${api}/reviewers`).flush([
      { reviewer_id: 2, max_papers: 2, user: { first_name: 'Jane', last_name: 'Reviewer' } },
      { reviewer_id: 3, max_papers: 1, user: { first_name: 'Rob', last_name: 'Smith' } }
    ]);
    httpMock.expectOne(`${api}/papers`).flush([
      { paper_id: 1, title: 'Under review', status: 'under_review' },
      { paper_id: 2, title: 'New paper', status: 'submitted' },
      { paper_id: 3, title: 'Done', status: 'accepted' }
    ]);
    httpMock.expectOne(`${api}/review-assignments`).flush([
      { assignment_id: 10, paper_id: 1, reviewer_id: 2, status: 'pending' }
    ]);
    fixture.detectChanges();
  });

  afterEach(() => vi.restoreAllMocks());

  const page = () => fixture.nativeElement as HTMLElement;

  it('lists only papers that still need reviewing, with their reviewer counts', () => {
    expect(component.papers.map(p => p.paper_id)).toEqual([1, 2]);
    expect(component.getAssignmentCount(1)).toBe(1);
    expect(component.getAssignmentCount(2)).toBe(0);
    expect(component.getReviewerName(2)).toBe('Jane Reviewer');
  });

  it('assigns a reviewer for 14 days and marks the paper under review', () => {
    const paper = component.papers[1];
    paper.selectedReviewerId = 3;

    component.assignReviewerToPaper(paper);

    const post = httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/review-assignments`);
    expect(post.request.body).toEqual(expect.objectContaining({ paper_id: 2, reviewer_id: 3, status: 'pending' }));
    const days = (Date.parse(post.request.body.due_date) - Date.parse(post.request.body.assigned_at)) / 86_400_000;
    expect(Math.round(days)).toBe(14);
    post.flush({});

    const put = httpMock.expectOne(r => r.method === 'PUT' && r.url === `${api}/papers/2`);
    expect(put.request.body.status).toBe('under_review');
    httpMock.expectOne(`${api}/review-assignments`).flush([]);

    fixture.detectChanges();
    expect(page().querySelector('[role="status"]')?.textContent).toContain('Assigned "New paper" to Rob');
    expect(window.alert).not.toHaveBeenCalled();
  });

  it('says on the page why an assignment failed', () => {
    const paper = component.papers[1];
    paper.selectedReviewerId = 3;
    component.assignReviewerToPaper(paper);

    httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/review-assignments`)
      .flush({ message: 'This paper already has enough reviewers' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(page().querySelector('[role="alert"]')?.textContent).toContain('This paper already has enough reviewers');
    expect(window.alert).not.toHaveBeenCalled();
  });

  it('says on the page when an assignment was removed', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    component.removeAssignment(10);

    httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/review-assignments/10`).flush(null);
    httpMock.expectOne(`${api}/review-assignments`).flush([]);
    fixture.detectChanges();

    expect(page().querySelector('[role="status"]')?.textContent).toContain('Assignment removed');
    expect(window.alert).not.toHaveBeenCalled();
  });

  // The server refuses it: nobody reviews their own paper
  it("doesn't offer a paper to the reviewer who wrote it", () => {
    component.reviewers = [
      { reviewer_id: 2, user_id: 7, max_papers: 2, user: { first_name: 'Jane', last_name: 'Reviewer' } },
      { reviewer_id: 3, user_id: 8, max_papers: 2, user: { first_name: 'Rob', last_name: 'Smith' } }
    ];
    component.papers = [{ paper_id: 2, title: 'New paper', status: 'submitted', submitted_by: 8 } as never];
    fixture.detectChanges();

    const offered = Array.from(page().querySelectorAll('#assign-reviewer-2 option')).map(o => o.textContent!.trim());
    expect(offered.some(o => o.startsWith('Jane'))).toBe(true);
    expect(offered.some(o => o.startsWith('Rob'))).toBe(false);
  });

  // The review points at its assignment, so removing it only ever failed
  it('offers Remove only while the review is still to come', () => {
    component.assignments = [
      { assignment_id: 10, paper_id: 1, reviewer_id: 2, status: 'pending' },
      { assignment_id: 12, paper_id: 2, reviewer_id: 3, status: 'reviewed' }
    ];
    fixture.detectChanges();

    const rows = Array.from(page().querySelectorAll('tbody tr'));
    const removeIn = (id: number) => rows.find(r => r.querySelector('.id-cell')?.textContent?.trim() === String(id))!
      .querySelector('.btn-remove');
    expect(removeIn(10)).not.toBeNull();
    expect(removeIn(12)).toBeNull();
  });

  it('names the paper of every assignment, decided papers too', () => {
    expect(component.getPaperTitle(3)).toBe('Done');
  });

  it("won't assign the same reviewer twice or a reviewer who is full", () => {
    const alreadyAssigned = component.papers[0];
    alreadyAssigned.selectedReviewerId = 2;
    component.assignReviewerToPaper(alreadyAssigned);

    component.assignments.push({ assignment_id: 11, paper_id: 5, reviewer_id: 3, status: 'pending' });
    const paper = component.papers[1];
    paper.selectedReviewerId = 3;
    component.assignReviewerToPaper(paper);

    httpMock.expectNone(r => r.method === 'POST');
    fixture.detectChanges();
    // The latest reason is the one on the page
    expect(page().querySelector('[role="alert"]')?.textContent).toContain('This reviewer has reached their maximum paper capacity');
    expect(window.alert).not.toHaveBeenCalled();
  });
});
