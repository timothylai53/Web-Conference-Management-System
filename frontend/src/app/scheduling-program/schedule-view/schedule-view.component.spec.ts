import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { ScheduleViewComponent } from './schedule-view.component';
import { environment } from '../../../environments/environment';

describe('ScheduleViewComponent', () => {
  let component: ScheduleViewComponent;
  let fixture: ComponentFixture<ScheduleViewComponent>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ScheduleViewComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(ScheduleViewComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    httpMock.expectOne(`${environment.apiUrl}/rooms`).flush([{ room_id: 1, name: 'Main Hall' }]);
    httpMock.expectOne(`${environment.apiUrl}/sessions`).flush([
      { session_id: 1, title: 'Afternoon', room_id: 1, start_time: '2027-03-01T14:00:00', end_time: '2027-03-01T15:00:00' },
      { session_id: 2, title: 'Morning', room_id: 2, start_time: '2027-03-01T09:00:00', end_time: '2027-03-01T10:00:00' },
      { session_id: 3, title: 'Next day', room_id: 1, start_time: '2027-03-02T09:00:00', end_time: '2027-03-02T10:00:00' }
    ]);
  });

  it('shows a week from Monday to Sunday', () => {
    expect(component.weekDays.map(d => d.name)).toEqual(['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']);
    expect(component.weekDays[0].fullDate.getDay()).toBe(1);
  });

  it("lists a day's sessions in time order with their room", () => {
    const day = component.getSessionsForDay(new Date('2027-03-01T12:00:00'));

    expect(day.map(s => s.title)).toEqual(['Morning', 'Afternoon']);
    expect(component.getRoomName(1)).toBe('Main Hall');
    expect(component.getRoomName(2)).toBe('Room 2');
  });

  // It always opened on the current week, so a conference in another week looked like an empty programme
  it('opens on the week of the next session when nothing is on this week', () => {
    // Monday 1 March 2027 is the week of the sessions above
    expect(component.weekDays[0].fullDate.toDateString()).toBe(new Date(2027, 2, 1).toDateString());
  });

  it('stays on this week when something is on', () => {
    const now = new Date();
    component.loadSessions();
    httpMock.expectOne(`${environment.apiUrl}/sessions`).flush([
      { session_id: 4, title: 'Today', room_id: 1, start_time: now.toISOString(), end_time: new Date(now.getTime() + 3_600_000).toISOString() },
      { session_id: 5, title: 'Later', room_id: 1, start_time: '2099-03-01T09:00:00', end_time: '2099-03-01T10:00:00' }
    ]);

    expect(component.weekDays.some(d => d.fullDate.toDateString() === now.toDateString())).toBe(true);
  });

  it('moves a whole week back and forth', () => {
    const monday = component.weekDays[0].fullDate.getTime();

    component.nextWeek();
    expect(Math.round((component.weekDays[0].fullDate.getTime() - monday) / 86_400_000)).toBe(7);

    component.previousWeek();
    component.previousWeek();
    expect(Math.round((monday - component.weekDays[0].fullDate.getTime()) / 86_400_000)).toBe(7);
  });
});
