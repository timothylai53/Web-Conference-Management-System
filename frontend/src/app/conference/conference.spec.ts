import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { ConferenceComponent } from './conference';
import { environment } from '../../environments/environment';

describe('ConferenceComponent', () => {
  let fixture: ComponentFixture<ConferenceComponent>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ConferenceComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(ConferenceComponent);
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  it('loads the conferences from the API', () => {
    httpMock.expectOne(`${environment.apiUrl}/conferences`)
      .flush([{ conference_id: 1, title: 'Smart Computing 2025', status: 'upcoming' }]);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Smart Computing 2025');
  });

  describe('details dialog', () => {
    const page = () => fixture.nativeElement as HTMLElement;

    beforeEach(() => {
      httpMock.expectOne(`${environment.apiUrl}/conferences`)
        .flush([{ conference_id: 1, title: 'Smart Computing 2025', status: 'upcoming' }]);
      fixture.detectChanges();
    });

    it('opens from the keyboard', () => {
      const title = page().querySelector('.conf-title') as HTMLElement;
      expect(title.getAttribute('tabindex')).toBe('0');
      title.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));
      fixture.detectChanges();
      expect(page().querySelector('[role="dialog"]')).not.toBeNull();
    });

    it('stays open when clicking inside and closes on the backdrop or Escape', () => {
      (page().querySelector('.conf-title') as HTMLElement).click();
      fixture.detectChanges();

      (page().querySelector('[role="dialog"]') as HTMLElement).click();
      fixture.detectChanges();
      expect(page().querySelector('[role="dialog"]')).not.toBeNull();

      (page().querySelector('[role="dialog"]') as HTMLElement)
        .dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
      fixture.detectChanges();
      expect(page().querySelector('[role="dialog"]')).toBeNull();

      (page().querySelector('.conf-title') as HTMLElement).click();
      fixture.detectChanges();
      (page().querySelector('.modal-backdrop') as HTMLElement).click();
      fixture.detectChanges();
      expect(page().querySelector('[role="dialog"]')).toBeNull();
    });
  });

  it("shows why the server won't delete a conference", () => {
    httpMock.expectOne(`${environment.apiUrl}/conferences`)
      .flush([{ conference_id: 1, title: 'Smart Computing 2025', status: 'upcoming' }]);
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    fixture.componentInstance.deleteConference(1);
    httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${environment.apiUrl}/conferences/1`)
      .flush({ message: 'This conference is still used by tracks; move or delete those first' }, { status: 409, statusText: 'Conflict' });
    fixture.componentRef.changeDetectorRef.markForCheck();
    fixture.detectChanges();

    const alert = (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]');
    expect(alert?.textContent).toContain('still used by tracks');
    httpMock.expectNone(`${environment.apiUrl}/conferences`);
  });
});
