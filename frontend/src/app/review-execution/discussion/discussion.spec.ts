import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { DiscussionComponent } from './discussion';
import { environment } from '../../../environments/environment';

describe('DiscussionComponent', () => {
  let component: DiscussionComponent;
  let fixture: ComponentFixture<DiscussionComponent>;
  let httpMock: HttpTestingController;
  const thread = `${environment.apiUrl}/discussions/paper/1`;
  const params = new BehaviorSubject(convertToParamMap({ paperId: '1' }));

  beforeEach(async () => {
    localStorage.clear();
    params.next(convertToParamMap({ paperId: '1' }));
    localStorage.setItem('currentUser', JSON.stringify({ user_id: 3, role: 'Reviewer' }));
    await TestBed.configureTestingModule({
      imports: [DiscussionComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { paramMap: params } }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(DiscussionComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => httpMock.verify());

  it("loads the paper's thread and shows who wrote each message", () => {
    httpMock.expectOne(thread).flush([
      { discussion_id: 7, paper_id: 1, participant_id: 4, participant_name: 'Rita Reviewer', message: 'Method looks weak', posted_at: '2026-12-31T02:00:00Z' },
      { discussion_id: 8, paper_id: 1, participant_id: 3, participant_name: 'Sam Smith', message: 'Agreed', posted_at: '2026-12-31T03:00:00Z' }
    ]);
    fixture.detectChanges();

    const items = (fixture.nativeElement as HTMLElement).querySelectorAll('.message');
    expect(items[0].textContent).toContain('Rita Reviewer');
    expect(items[0].textContent).toContain('Method looks weak');
    // the logged-in user's own message
    expect(items[1].textContent).toContain('You');
    expect(items[1].classList).toContain('mine');
  });

  it('posts the paper and message only, then reloads the thread', () => {
    httpMock.expectOne(thread).flush([]);
    component.newMessage = '  Agree with R2  ';
    component.send();

    const post = httpMock.expectOne(`${environment.apiUrl}/discussions`);
    expect(post.request.method).toBe('POST');
    expect(post.request.body).toEqual({ paper_id: 1, message: 'Agree with R2' });
    post.flush({});

    httpMock.expectOne(thread).flush([]);
    expect(component.newMessage).toBe('');
  });

  it('does not send an empty message', () => {
    httpMock.expectOne(thread).flush([]);
    component.newMessage = '   ';
    component.send();
    httpMock.expectNone(`${environment.apiUrl}/discussions`);
  });

  it('loads the other thread when the route moves to another paper', () => {
    httpMock.expectOne(thread).flush([]);
    params.next(convertToParamMap({ paperId: '2' }));
    httpMock.expectOne(`${environment.apiUrl}/discussions/paper/2`).flush([]);
    expect(component.paperId).toBe(2);
  });

  it('says so when the user is not on this paper', () => {
    httpMock.expectOne(thread).flush({}, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();
    expect(component.errorMessage).toContain('assigned');
  });
});
