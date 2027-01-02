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

  describe('tracks and conferences', () => {
    const page = () => fixture.nativeElement as HTMLElement;
    const tracks = [
      { track_id: 1, conference_id: 1, name: 'Artificial Intelligence' },
      { track_id: 5, conference_id: 2, name: 'Bioinformatics' }
    ];
    const conferences = [
      { conference_id: 1, title: 'ICSC', location: 'Penang', start_date: '2027-08-10', end_date: '2027-08-12', status: 'upcoming' as const },
      { conference_id: 2, title: 'BIOC', location: 'Perak', start_date: '2027-09-10', end_date: '2027-09-12', status: 'upcoming' as const }
    ];

    // Both load at once; the track name used to be looked up only when the papers arrived
    it("names each paper's track even when the tracks arrive after the papers", () => {
      component.loadTracks();
      component.loadPapers();
      httpMock.expectOne(`${api}/papers/user/8`).flush([{ paper_id: 3, track_id: 1, conference_id: 1, title: 'Robots', status: 'submitted' }]);
      httpMock.expectOne(`${api}/tracks`).flush(tracks);
      fixture.detectChanges();

      expect(page().textContent).toContain('Artificial Intelligence');
      expect(page().textContent).not.toContain('Unknown Track');
    });

    it("doesn't make up tracks when they can't be loaded", () => {
      component.loadTracks();
      httpMock.expectOne(`${api}/tracks`).flush(null, { status: 500, statusText: 'Server Error' });

      expect(component.tracks).toEqual([]);
      expect(component.errorMessage).toContain('tracks');
    });

    it('offers only the tracks of the chosen conference, as numbers', () => {
      component.tracks = tracks;
      component.conferences = conferences;
      component.showWizard();
      fixture.detectChanges();

      const conference = page().querySelector('#paper-conference-id') as HTMLSelectElement;
      conference.selectedIndex = 2;
      conference.dispatchEvent(new Event('change'));
      fixture.detectChanges();

      expect(component.paperInfo.conference_id).toBe(2);
      const offered = Array.from(page().querySelectorAll('#paper-track-id option')).map(o => o.textContent?.trim());
      expect(offered).toEqual(['Select a track', 'Bioinformatics']);
    });

    const day = (offset: number) => {
      const d = new Date();
      d.setDate(d.getDate() + offset);
      return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    };
    const offeredConferences = () => Array.from(page().querySelectorAll('#paper-conference-id option'))
      .map(o => o.textContent!.trim().split(' - ')[0]);

    // The server turns these away, so the author only found out after filling in every step
    it('offers a new paper only the conferences still taking papers', () => {
      component.conferences = [
        { ...conferences[0], conference_id: 1, title: 'Open' },
        { ...conferences[0], conference_id: 2, title: 'Finished', status: 'completed' },
        { ...conferences[0], conference_id: 3, title: 'Closed', submission_deadline: day(-1) },
        { ...conferences[0], conference_id: 4, title: 'Last day', submission_deadline: day(0) },
        { ...conferences[0], conference_id: 5, title: 'Late window', submission_deadline: day(-2), late_submission_deadline: day(0) }
      ];
      component.showWizard();
      fixture.detectChanges();

      expect(offeredConferences()).toEqual(['Select a conference', 'Open', 'Last day', 'Late window']);
    });

    it("keeps an amended paper's conference on offer after submissions closed", () => {
      component.conferences = [{ ...conferences[0], conference_id: 3, title: 'Closed', submission_deadline: day(-1) }];
      component.showAmendWizard({ paper_id: 3, title: 'Robots', abstractText: 'About robots', track_id: 1, conference_id: 3, status: 'rejected' });
      httpMock.match(() => true).forEach(req => req.flush([]));
      fixture.detectChanges();

      expect(offeredConferences()).toContain('Closed');
    });

    it('needs a conference before the paper can be sent', () => {
      component.paperInfo = { title: 'Robots', abstractText: 'About robots', track_id: 1, conference_id: 0 };
      expect(component.missingInfo()).toBe('Please select a conference');
    });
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
      httpMock.expectNone(r => r.method === 'DELETE');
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
      httpMock.expectNone(r => r.method === 'DELETE');

      done = component.submitPaper();
      httpMock.expectOne(`${api}/files/upload`).flush({ filename: 'stored.pdf' });
      await done;
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers`)
        .flush({ message: 'Please upload the paper file' }, { status: 400, statusText: 'Bad Request' });
      fixture.detectChanges();

      expect(page().querySelector('[role="alert"]')?.textContent).toContain('Please upload the paper file');
      expect(alert).not.toHaveBeenCalled();
    });

    // The file goes up first; once the paper is refused nothing names it, so it sat in the upload folder for good
    it('takes back the file it uploaded when the new paper is refused', async () => {
      withFile();
      const done = component.submitPaper();
      httpMock.expectOne(`${api}/files/upload`).flush({ filename: 'stored.pdf' });
      await done;
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers`)
        .flush({ message: 'Submissions for this conference have closed' }, { status: 409, statusText: 'Conflict' });

      httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/files/upload/stored.pdf`).flush({});
      expect(component.errorMessage).toBe('Submissions for this conference have closed');
    });

    it("takes back the file it uploaded when the paper doesn't reach the server", async () => {
      withFile();
      const done = component.submitPaper();
      httpMock.expectOne(`${api}/files/upload`).flush({ filename: 'stored.pdf' });
      await done;
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers`).error(new ProgressEvent('error'));

      httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/files/upload/stored.pdf`).flush({});
      expect(component.errorMessage).not.toBe('');
    });

    it('takes back the new file it uploaded when the amendment is refused', async () => {
      component.isAmendment = true;
      component.amendingPaperId = 3;
      withFile();
      const done = component.submitPaper();
      httpMock.expectOne(`${api}/files/upload`).flush({ filename: 'amended.pdf' });
      await done;
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers/3/amend`)
        .flush({ message: 'Only a rejected paper can be amended' }, { status: 400, statusText: 'Bad Request' });

      httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/files/upload/amended.pdf`).flush({});
      expect(component.errorMessage).toBe('Only a rejected paper can be amended');
    });

    it('says on the page whether an amendment was sent', async () => {
      component.isAmendment = true;
      component.amendingPaperId = 3;

      await component.submitPaper();
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers/3/amend`)
        .flush({ message: 'Only a rejected paper can be amended' }, { status: 409, statusText: 'Conflict' });
      expect(component.errorMessage).toBe('Only a rejected paper can be amended');
      httpMock.expectNone(r => r.method === 'DELETE');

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

    // The amend wizard showed the co-authors for editing, then threw the changes away
    it('saves the co-authors edited while amending in place of the old ones', async () => {
      component.showAmendWizard({ paper_id: 3, title: 'Robots', abstractText: 'About robots', track_id: 1, conference_id: 1, status: 'rejected' });
      httpMock.expectOne(`${api}/author/paper/3`).flush([
        { author_id: 40, paper_id: 3, first_name: 'Ada', last_name: 'Lovelace', email: 'ada@uni.edu', is_corresponding_author: true, author_order: 1 }
      ]);
      component.authors[0].last_name = 'King';
      component.authors.push({ first_name: 'Alan', last_name: 'Turing', email: 'alan@uni.edu', affiliation: '', is_corresponding_author: false, author_order: 2 });
      component.selectedKeywords = [];

      await component.submitPaper();
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/papers/3/amend`).flush({ paper_id: 3 });
      httpMock.match(r => r.method === 'GET').forEach(req => req.flush([]));

      httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/author/40`).flush(null);
      const posts = httpMock.match(r => r.method === 'POST' && r.url === `${api}/author`);
      expect(posts.map(p => [p.request.body.paper_id, p.request.body.last_name])).toEqual([[3, 'King'], [3, 'Turing']]);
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
    component.showDetail({ paper_id: 3, title: 'Robots', track_id: 1, abstractText: 'About robots', status: 'accepted' });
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
