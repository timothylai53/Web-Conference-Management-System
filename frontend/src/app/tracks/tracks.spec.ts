import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { TracksComponent } from './tracks';
import { environment } from '../../environments/environment';

describe('TracksComponent', () => {
  let component: TracksComponent;
  let fixture: ComponentFixture<TracksComponent>;
  let httpMock: HttpTestingController;
  const api = environment.apiUrl;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TracksComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(TracksComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();

    httpMock.expectOne(`${api}/conferences`).flush([
      { conference_id: 1, title: 'Smart Computing' },
      { conference_id: 2, title: 'Data Science' }
    ]);
    httpMock.expectOne(`${api}/tracks`).flush([
      { track_id: 10, conference_id: 1, name: 'AI' },
      { track_id: 11, conference_id: 1, name: 'IoT' },
      { track_id: 12, conference_id: 2, name: 'Statistics' }
    ]);
  });

  afterEach(() => vi.restoreAllMocks());

  it('shows every track with its conference, then filters by conference', () => {
    expect(component.displayedTracks.length).toBe(3);
    expect(component.getConferenceName(2)).toBe('Data Science');
    expect(component.getConferenceName(9)).toBe('Unknown Conference');

    component.selectedConferenceId = '1';
    component.applyFilter();

    expect(component.displayedTracks.map(t => t.name)).toEqual(['AI', 'IoT']);
  });

  it('deletes a track only after confirming', () => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    component.deleteTrack(10);
    httpMock.expectNone(r => r.method === 'DELETE');

    confirm.mockReturnValue(true);
    component.deleteTrack(10);
    httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/tracks/10`).flush(null);

    expect(component.displayedTracks.map(t => t.track_id)).toEqual([11, 12]);
  });

  it("keeps the track and shows why the server won't delete it", () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    component.deleteTrack(10);
    httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/tracks/10`)
      .flush({ message: 'This track is still used by papers; move or delete those first' }, { status: 409, statusText: 'Conflict' });
    fixture.componentRef.changeDetectorRef.markForCheck();
    fixture.detectChanges();

    expect(component.displayedTracks.map(t => t.track_id)).toContain(10);
    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain('still used by papers');
  });
});
