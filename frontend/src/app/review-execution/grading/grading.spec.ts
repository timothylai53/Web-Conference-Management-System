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
    expect(navigate).toHaveBeenCalledWith(['/review-execution/dashboard']);
  });

  it('needs a recommendation before sending anything', () => {
    component.recommendation = '';
    component.submitReview();

    httpMock.expectNone(r => r.method === 'POST');
    expect(window.alert).toHaveBeenCalled();
  });
});
