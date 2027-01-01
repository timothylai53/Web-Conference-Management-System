import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';

import { SessionCreatorComponent } from './session-creator.component';
import { environment } from '../../../environments/environment';

describe('SessionCreatorComponent', () => {
  let component: SessionCreatorComponent;
  let fixture: ComponentFixture<SessionCreatorComponent>;
  let httpMock: HttpTestingController;
  const sessionsUrl = `${environment.apiUrl}/sessions`;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SessionCreatorComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(SessionCreatorComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    httpMock.match(() => true);
  });

  function fillIn() {
    component.session = { title: 'Keynote', room_id: 4, start_time: '2027-03-01T09:30', end_time: '2027-03-01T10:30' };
  }

  it('shows why the server refused a session and keeps the form filled in', () => {
    fillIn();
    component.saveSession();

    httpMock.expectOne(r => r.method === 'POST' && r.url === sessionsUrl).flush(
      { message: 'The room is already booked for "Panel" at that time' },
      { status: 409, statusText: 'Conflict' }
    );
    fixture.detectChanges();

    expect(component.errorMessage).toBe('The room is already booked for "Panel" at that time');
    expect(component.session.title).toBe('Keynote');
    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain('already booked');
  });

  it('clears the message and the form after a successful save', () => {
    component.errorMessage = 'old problem';
    fillIn();
    component.saveSession();

    httpMock.expectOne(r => r.method === 'POST' && r.url === sessionsUrl).flush({ session_id: 12 });
    fixture.detectChanges();

    expect(component.errorMessage).toBe('');
    expect(component.session).toEqual({});
    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
  });

  it("shows why the server won't delete a session", () => {
    const scroll = vi.spyOn(window, 'scrollTo').mockImplementation(() => undefined);

    component.deleteSession(3);
    httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${sessionsUrl}/3`)
      .flush({ message: 'This session is still used by schedules; move or delete those first' }, { status: 409, statusText: 'Conflict' });

    expect(component.errorMessage).toContain('still used by schedules');
    expect(scroll).toHaveBeenCalledWith({ top: 0, behavior: 'smooth' });
    scroll.mockRestore();
  });
});
