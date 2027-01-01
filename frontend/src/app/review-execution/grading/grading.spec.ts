import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { GradingComponent } from './grading';
import { environment } from '../../../environments/environment';

describe('GradingComponent', () => {
  let component: GradingComponent;
  let fixture: ComponentFixture<GradingComponent>;
  let httpMock: HttpTestingController;
  const api = environment.apiUrl;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [GradingComponent],
      providers: [
        provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ assignmentId: '100' }) } } }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(GradingComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    vi.spyOn(window, 'alert').mockImplementation(() => undefined);
    fixture.detectChanges();

    httpMock.expectOne(`${api}/score-criteria`).flush([
      { criterion_id: 1, name: 'Originality' },
      { criterion_id: 2, name: 'Technical Quality' },
      { criterion_id: 3, name: 'Clarity' },
      { criterion_id: 4, name: 'Significance' }
    ]);
    httpMock.expectOne(`${api}/review-assignments/100`).flush({ assignment_id: 100, paper_id: 3, reviewer_id: 30 });
    httpMock.expectOne(`${api}/papers/3`).flush({ paper_id: 3, title: 'Upload check' });
  });

  afterEach(() => vi.restoreAllMocks());

  it('scores the criteria the server defines, out of 100 overall', () => {
    expect(component.scoreCriteria.map(c => c.name)).toEqual(['Originality', 'Technical Quality', 'Clarity', 'Significance']);

    [10, 10, 5, 5].forEach((score, i) => component.scoreCriteria[i].score = score);
    component.onScoreChange();

    expect(component.overallScore).toBe(75);
  });

  it('sends each criterion score and the confidence with the review', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    [8, 6, 7, 9].forEach((score, i) => component.scoreCriteria[i].score = score);
    component.onScoreChange();
    component.recommendation = 'accept';
    component.confidence = 4;

    component.submitReview();

    const post = httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/reviews`);
    expect(post.request.body).toEqual(expect.objectContaining({
      assignment_id: 100,
      overall_score: 75,
      recommendation: 'accept',
      confidence: 4,
      scores: [
        { criterion_id: 1, score: 8 },
        { criterion_id: 2, score: 6 },
        { criterion_id: 3, score: 7 },
        { criterion_id: 4, score: 9 }
      ]
    }));
    post.flush({ review_id: 60 });
    // The dashboard shows it, since this page is left
    expect(navigate).toHaveBeenCalledWith(['/review-execution/dashboard'], { state: { message: 'Review submitted' } });
    expect(window.alert).not.toHaveBeenCalled();
  });

  const pageAlert = () => {
    fixture.detectChanges();
    return (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent ?? '';
  };

  it('needs a recommendation before sending anything, and says so on the page', () => {
    component.recommendation = '';
    component.submitReview();

    httpMock.expectNone(r => r.method === 'POST');
    expect(pageAlert()).toContain('Please select a recommendation before submitting');
    expect(window.alert).not.toHaveBeenCalled();
  });

  it('shows why the server refused the review', () => {
    component.recommendation = 'accept';
    component.submitReview();

    httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/reviews`)
      .flush({ message: 'Scores must be between 0 and 10' }, { status: 400, statusText: 'Bad Request' });

    expect(pageAlert()).toContain('Scores must be between 0 and 10');
    expect(window.alert).not.toHaveBeenCalled();
  });

  it('says on the page when the paper or the assignment could not be loaded', () => {
    component.paper = { ...component.paper!, submission_file: 'stored.pdf' };
    component.downloadPaper();
    httpMock.expectOne(r => r.url.includes('/files/stored.pdf')).flush(null, { status: 404, statusText: 'Not Found' });
    expect(pageAlert()).toContain('Could not download the paper.');

    component.loadAssignmentDetails();
    httpMock.expectOne(`${api}/review-assignments/100`).flush(null, { status: 403, statusText: 'Forbidden' });
    expect(pageAlert()).toContain('Failed to load assignment details');
    expect(window.alert).not.toHaveBeenCalled();
  });
});
