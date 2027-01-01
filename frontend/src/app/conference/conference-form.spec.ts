import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { ConferenceFormComponent } from './conference-form';
import { environment } from '../../environments/environment';

describe('ConferenceFormComponent', () => {
  const api = `${environment.apiUrl}/conferences`;
  let httpMock: HttpTestingController;

  function create(id: string | null) {
    TestBed.configureTestingModule({
      imports: [ConferenceFormComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap(id ? { id } : {}) } } }
      ]
    });
    const fixture = TestBed.createComponent(ConferenceFormComponent);
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    return { fixture, component: fixture.componentInstance };
  }

  afterEach(() => vi.restoreAllMocks());

  it('asks for the required fields before sending anything', () => {
    const { component } = create(null);
    component.conference.title = 'ICSC';
    component.onSubmit();

    httpMock.expectNone(api);
    expect(component.errorMessage).toBe('Please fill in all required fields marked with *');
  });

  it("shows the server's reason when it refuses the conference", () => {
    const { component, fixture } = create(null);
    Object.assign(component.conference, { title: 'ICSC', acronym: 'ICSC', start_date: '2027-08-12', end_date: '2027-08-10' });
    component.onSubmit();

    httpMock.expectOne(r => r.method === 'POST' && r.url === api)
      .flush({ message: "A conference can't end before it starts" }, { status: 400, statusText: 'Bad Request' });
    fixture.componentRef.changeDetectorRef.markForCheck();
    fixture.detectChanges();

    expect(component.errorMessage).toBe("A conference can't end before it starts");
    expect(fixture.nativeElement.textContent).toContain("can't end before it starts");
  });

  it('loads a conference for editing, with dates ready for the date inputs, and saves it', () => {
    const { component } = create('1');
    httpMock.expectOne(`${api}/1`).flush({
      conference_id: 1, title: 'ICSC', acronym: 'ICSC', start_date: '2027-08-10T00:00:00', end_date: '2027-08-12T00:00:00'
    });
    expect(component.conference.start_date).toBe('2027-08-10');

    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    component.onSubmit();
    httpMock.expectOne(r => r.method === 'PUT' && r.url === `${api}/1`).flush({});

    expect(navigate).toHaveBeenCalledWith(['/conference']);
  });
});
