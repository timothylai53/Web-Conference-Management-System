import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { Location } from '@angular/common';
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

  afterEach(() => vi.restoreAllMocks());

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('shows when each conference starts in the conference list', () => {
    component.conferences = [
      { conference_id: 1, title: 'ICSC', location: 'Penang', start_date: '2027-08-10', end_date: '2027-08-12', status: 'upcoming' }
    ];
    component.showWizard();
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

  describe('submitting', () => {
    const ada = { first_name: 'Ada', last_name: 'Lovelace', email: 'ada@uni.edu', affiliation: '', is_corresponding_author: true, author_order: 1 };
    let alert: ReturnType<typeof vi.spyOn>;

    beforeEach(() => {
      alert = vi.spyOn(window, 'alert').mockImplementation(() => undefined);
      component.paperInfo = { title: 'Robots', abstractText: 'About robots', track_id: 1, conference_id: 1 };
      component.authors = [ada];
    });

    afterEach(() => vi.restoreAllMocks());

    it("won't submit a new paper without its file, and says why on the page", async () => {
      await component.submitPaper();

      httpMock.expectNone(r => r.method === 'POST');
      expect(component.errorMessage).toBe('Please upload a submission file');
      expect(alert).not.toHaveBeenCalled();
    });

    it('checks the paper details and authors too', async () => {
      component.fileInfo.submission_file = new File(['%PDF'], 'robots.pdf', { type: 'application/pdf' });
      component.paperInfo.title = ' ';
      await component.submitPaper();
      expect(component.errorMessage).toBe('Please enter paper title');

      component.paperInfo.title = 'Robots';
      component.authors = [{ ...ada, email: '' }];
      await component.submitPaper();
      expect(component.errorMessage).toBe('Please fill in author first name and email');

      httpMock.expectNone(r => r.method === 'POST');
    });

    const withFile = () => {
      component.fileInfo.submission_file = new File(['%PDF'], 'robots.pdf', { type: 'application/pdf' });
    };
    const page = () => fixture.nativeElement as HTMLElement;

    it('says on the page when the paper was sent', async () => {
      withFile();
      const done = component.submitPaper();
      httpMock.expectOne(`${api}/files/upload`).flush({ filename: 'stored.pdf' });
      await done;
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers`).flush({ paper_id: 7 });
      httpMock.match(() => true);
      fixture.detectChanges();

      expect(page().querySelector('[role="status"]')?.textContent).toContain('Paper submitted');
      expect(alert).not.toHaveBeenCalled();
    });

    it("shows the server's reason when the paper or its file is refused", async () => {
      withFile();
      let done = component.submitPaper();
      httpMock.expectOne(`${api}/files/upload`)
        .flush({ message: 'Only PDF, PNG or JPEG files can be uploaded' }, { status: 400, statusText: 'Bad Request' });
      await done;
      expect(component.errorMessage).toBe('Only PDF, PNG or JPEG files can be uploaded');

      done = component.submitPaper();
      httpMock.expectOne(`${api}/files/upload`).flush({ filename: 'stored.pdf' });
      await done;
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers`)
        .flush({ message: 'Please upload the paper file' }, { status: 400, statusText: 'Bad Request' });
      fixture.detectChanges();

      expect(page().querySelector('[role="alert"]')?.textContent).toContain('Please upload the paper file');
      expect(alert).not.toHaveBeenCalled();
    });

    it('says on the page whether an amendment was sent', async () => {
      component.isAmendment = true;
      component.amendingPaperId = 3;

      await component.submitPaper();
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers/3/amend`)
        .flush({ message: 'Only a rejected paper can be amended' }, { status: 409, statusText: 'Conflict' });
      expect(component.errorMessage).toBe('Only a rejected paper can be amended');

      component.paperInfo = { title: 'Robots', abstractText: 'About robots', track_id: 1, conference_id: 1 };
      component.isAmendment = true;
      component.amendingPaperId = 3;
      await component.submitPaper();
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers/3/amend`).flush({ paper_id: 3 });
      httpMock.match(() => true);
      fixture.detectChanges();

      expect(page().querySelector('[role="status"]')?.textContent).toContain('Paper amended and resubmitted');
      expect(alert).not.toHaveBeenCalled();
    });

    it('lets an amendment keep the file it already has', async () => {
      component.isAmendment = true;
      component.amendingPaperId = 3;

      await component.submitPaper();

      const amend = httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers/3/amend`);
      expect(amend.request.body.submission_file).toBeUndefined();
    });
  });

  it('shows why the author was sent here instead of registration', () => {
    vi.spyOn(TestBed.inject(Location), 'getState').mockReturnValue({ message: 'Registration and payment open once one of your papers is accepted.' });

    component.ngOnInit();
    httpMock.match(() => true);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent)
      .toContain('Registration and payment open once one of your papers is accepted.');
  });

  it('says on the page when a paper was withdrawn', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const alert = vi.spyOn(window, 'alert').mockImplementation(() => undefined);

    component.withdrawPaper(3);
    httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/papers/3`).flush(null);
    httpMock.match(() => true);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('[role="status"]')?.textContent).toContain('Paper withdrawn');
    expect(alert).not.toHaveBeenCalled();
    vi.restoreAllMocks();
  });

  it("doesn't offer a camera-ready upload that doesn't exist yet", () => {
    component.showDetail({ paper_id: 3, title: 'Robots', track_id: 1, trackName: 'AI', abstractText: 'About robots', status: 'accepted' });
    fixture.detectChanges();

    const page = fixture.nativeElement as HTMLElement;
    expect(Array.from(page.querySelectorAll('button')).some(b => b.textContent?.includes('Camera-Ready'))).toBe(false);
    expect(page.textContent).toContain("Camera-ready upload isn't available yet");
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
