import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { TrackFormComponent } from './track-form';
import { environment } from '../../environments/environment';

describe('TrackFormComponent', () => {
  let httpMock: HttpTestingController;

  function create() {
    TestBed.configureTestingModule({
      imports: [TrackFormComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({}) } } }
      ]
    });
    const fixture = TestBed.createComponent(TrackFormComponent);
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    httpMock.expectOne(`${environment.apiUrl}/conferences`).flush([
      { conference_id: 4, title: 'Smart Computing' },
      { conference_id: 5, title: 'Data Science' }
    ]);
    return { fixture, component: fixture.componentInstance };
  }

  it('starts a new track on the first conference', () => {
    const { component } = create();
    expect(component.track.conference_id).toBe(4);
  });

  it("shows the server's reason when saving fails", () => {
    const { component, fixture } = create();
    component.track.name = 'AI';
    component.onSubmit();

    httpMock.expectOne(r => r.method === 'POST' && r.url === `${environment.apiUrl}/tracks`)
      .flush({ message: 'Only the Chair can add tracks' }, { status: 403, statusText: 'Forbidden' });
    fixture.componentRef.changeDetectorRef.markForCheck();
    fixture.detectChanges();

    expect(component.errorMessage).toBe('Only the Chair can add tracks');
  });
});
