import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { ReviewerDashboardComponent } from './reviewer-dashboard';
import { environment } from '../../../environments/environment';

describe('ReviewerDashboardComponent', () => {
  let component: ReviewerDashboardComponent;
  let fixture: ComponentFixture<ReviewerDashboardComponent>;
  let httpMock: HttpTestingController;
  const api = environment.apiUrl;

  beforeEach(async () => {
    localStorage.clear();
    localStorage.setItem('currentUser', JSON.stringify({ user_id: 9, role: 'Reviewer', first_name: 'Jane', last_name: 'Reviewer' }));
    await TestBed.configureTestingModule({
      imports: [ReviewerDashboardComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(ReviewerDashboardComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => localStorage.clear());

  it("loads the assignments of the logged-in reviewer's own profile", () => {
    httpMock.expectOne(`${api}/reviewers`).flush([
      { reviewer_id: 1, user_id: 4 },
      { reviewer_id: 2, user_id: 9 }
    ]);
    httpMock.expectOne(`${api}/reviewers/2/assignments`).flush([
      { assignment_id: 2, paper_id: 3, paperTitle: 'Upload check', status: 'pending', dueDate: '2027-01-14' }
    ]);
    // TestBed is zoneless, so mark the view after changing state outside an Angular event
    fixture.componentRef.changeDetectorRef.markForCheck();
    fixture.detectChanges();

    expect(component.papers.length).toBe(1);
    expect(fixture.nativeElement.textContent).toContain('Upload check');
  });

  it('opens the grading page or the discussion for a paper', () => {
    httpMock.match(() => true);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    component.reviewPaper(2);
    component.discussPaper(3);

    expect(navigate).toHaveBeenCalledWith(['/review-execution/grading', 2]);
    expect(navigate).toHaveBeenCalledWith(['/review-execution/discussion', 3]);
  });
});
