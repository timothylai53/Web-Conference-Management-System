import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';

import { PaperSubmission } from './paper-submission';
import { environment } from '../../environments/environment';

describe('PaperSubmission', () => {
  let component: PaperSubmission;
  let fixture: ComponentFixture<PaperSubmission>;
  let httpMock: HttpTestingController;
  const api = environment.apiUrl;

  beforeEach(async () => {
    localStorage.clear();
    localStorage.setItem('currentUser', JSON.stringify({ user_id: 8 }));
    await TestBed.configureTestingModule({
      imports: [PaperSubmission],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    })
    .compileComponents();

    fixture = TestBed.createComponent(PaperSubmission);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    // Page start-up requests (conferences, tracks, papers) aren't what these tests are about
    httpMock.match(() => true);
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('shows when each conference starts in the conference list', () => {
    component.conferences = [
      { conference_id: 1, title: 'ICSC', location: 'Penang', start_date: '2027-08-10', end_date: '2027-08-12', status: 'upcoming' }
    ];
    component.showWizard();
    fixture.componentRef.changeDetectorRef.markForCheck();
    fixture.detectChanges();

    const option = fixture.nativeElement.querySelector('#paper-conference-id option:nth-child(2)') as HTMLOptionElement;
    expect(option.textContent).toContain('ICSC - Penang (Aug 10, 2027)');
  });

  it('saves every co-author with their details', () => {
    component.authors = [
      { first_name: 'Ada', last_name: 'Lovelace', email: 'ada@uni.edu', affiliation: 'UUM', is_corresponding_author: true, author_order: 1 },
      { first_name: 'Alan', last_name: 'Turing', email: 'alan@uni.edu', affiliation: '', is_corresponding_author: false, author_order: 2 }
    ];
    component.selectedKeywords = [];

    component.saveAuthorsAndKeywords(3);

    const posts = httpMock.match(r => r.method === 'POST' && r.url === `${api}/author`);
    expect(posts.map(p => p.request.body)).toEqual([
      { paper_id: 3, first_name: 'Ada', last_name: 'Lovelace', email: 'ada@uni.edu', affiliation: 'UUM', is_corresponding_author: true, author_order: 1 },
      { paper_id: 3, first_name: 'Alan', last_name: 'Turing', email: 'alan@uni.edu', affiliation: '', is_corresponding_author: false, author_order: 2 }
    ]);
  });

  it('links each keyword to the paper once it exists', () => {
    component.authors = [];
    component.selectedKeywords = ['Robotics'];

    component.saveAuthorsAndKeywords(3);

    const create = httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/keywords`);
    expect(create.request.body).toEqual({ keyword: 'Robotics' });
    create.flush({ keyword_id: 9, keyword: 'Robotics' });

    const link = httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/paper-keywords`);
    expect(link.request.body).toEqual({ paper_id: 3, keyword_id: 9 });
  });

  it("shows why a paper can't be withdrawn instead of a generic failure", () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const alert = vi.spyOn(window, 'alert').mockImplementation(() => undefined);

    component.withdrawPaper(3);
    httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/papers/3`)
      .flush({ message: "This paper is already with its reviewers, so it can't be withdrawn; ask the Chair" }, { status: 409, statusText: 'Conflict' });

    expect(component.errorMessage).toBe("This paper is already with its reviewers, so it can't be withdrawn; ask the Chair");
    expect(alert).not.toHaveBeenCalled();
    vi.restoreAllMocks();
  });
});
