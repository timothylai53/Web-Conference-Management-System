import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { RoomManagerComponent } from './room-manager.component';
import { environment } from '../../../environments/environment';

describe('RoomManagerComponent', () => {
  let component: RoomManagerComponent;
  let fixture: ComponentFixture<RoomManagerComponent>;
  let httpMock: HttpTestingController;
  const rooms = `${environment.apiUrl}/rooms`;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RoomManagerComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(RoomManagerComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    httpMock.expectOne(rooms).flush([{ room_id: 1, name: 'Main Hall', capacity: 200 }]);
  });

  it("shows the server's reason when a room is refused and keeps the form", () => {
    component.room = { name: 'Hall B', capacity: 0 };
    component.saveRoom();

    httpMock.expectOne(r => r.method === 'POST' && r.url === rooms)
      .flush({ message: "A room's capacity must be at least 1" }, { status: 400, statusText: 'Bad Request' });
    fixture.componentRef.changeDetectorRef.markForCheck();
    fixture.detectChanges();

    expect(component.errorMessage).toBe("A room's capacity must be at least 1");
    expect(component.room.name).toBe('Hall B');
    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain('at least 1');
  });

  it('explains why a room in use cannot be deleted, scrolling up to the message', () => {
    const scroll = vi.spyOn(window, 'scrollTo').mockImplementation(() => undefined);
    component.deleteRoom(1);

    httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${rooms}/1`)
      .flush({ message: 'Main Hall is still used by 2 sessions; move them to another room first' },
        { status: 409, statusText: 'Conflict' });

    expect(component.errorMessage).toContain('still used by 2 sessions');
    // The delete button is down in the list; the message is above the form
    expect(scroll).toHaveBeenCalledWith({ top: 0, behavior: 'smooth' });
    scroll.mockRestore();
  });

  it('clears the form and the message after saving', () => {
    component.errorMessage = 'old problem';
    component.room = { name: 'Hall B', capacity: 50 };
    component.saveRoom();

    httpMock.expectOne(r => r.method === 'POST' && r.url === rooms).flush({ room_id: 2 });
    httpMock.expectOne(rooms).flush([]);

    expect(component.errorMessage).toBe('');
    expect(component.room).toEqual({});
  });
});
