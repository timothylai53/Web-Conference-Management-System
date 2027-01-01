import { Component, OnInit, inject } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';

import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';

import { SessionService } from '../services/session.service';
import { RoomService } from '../services/room.service';
import { Room, Session } from '../schedule.model';
import { serverMessage } from '../../shared/server-message';

@Component({
  selector: 'app-session-creator',
  standalone: true,
  imports: [FormsModule, RouterModule],
  templateUrl: './session-creator.component.html',
  styleUrls: ['../schedule-view/schedule-view.component.css'],
  providers: [SessionService, RoomService]
})
export class SessionCreatorComponent implements OnInit {
  private sessionService = inject(SessionService);
  private roomService = inject(RoomService);


  session: Partial<Session> = {};
  sessions: Session[] = [];
  rooms: Room[] = [];
  /** Why the last save was refused (e.g. the room is taken); empty when there is nothing to report. */
  errorMessage = '';

  ngOnInit(): void {
    this.loadRooms();
    this.loadSessions();
  }

  loadRooms() {
    this.roomService.getRooms().subscribe(data => {
      this.rooms = data;
    });
  }

  loadSessions() {
    this.sessionService.getSessions().subscribe(data => {
      this.sessions = data;
    });
  }

  saveSession() {
    // Create a copy of the session with properly formatted timestamps
    const sessionData = {
      ...this.session,
      start_time: this.session.start_time ? new Date(this.session.start_time).toISOString() : undefined,
      end_time: this.session.end_time ? new Date(this.session.end_time).toISOString() : undefined
    };

    const save = this.session.session_id
      ? this.sessionService.updateSession(this.session.session_id, sessionData)
      : this.sessionService.addSession(sessionData);
    save.subscribe({
      next: () => {
        this.errorMessage = '';
        this.session = {};
        this.loadSessions();
      },
      // Keep what was typed so the time or room can be changed
      error: (err: HttpErrorResponse) => {
        this.errorMessage = err.error?.message || 'The session could not be saved. Please try again.';
      }
    });
  }

  editSession(session: Session) {
    this.session = { 
      ...session,
      start_time: this.formatDateTimeLocal(session.start_time),
      end_time: this.formatDateTimeLocal(session.end_time)
    };
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  formatDateTimeLocal(dateTime: string): string {
    if (!dateTime) return '';
    const date = new Date(dateTime);
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    const hours = String(date.getHours()).padStart(2, '0');
    const minutes = String(date.getMinutes()).padStart(2, '0');
    return `${year}-${month}-${day}T${hours}:${minutes}`;
  }

  formatDateTime(dateTime: string): string {
    if (!dateTime) return '';
    const date = new Date(dateTime);
    return date.toLocaleString('en-US', {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
      hour12: true
    });
  }

  deleteSession(id: number) {
    this.sessionService.deleteSession(id).subscribe({
      next: () => {
        this.errorMessage = '';
        this.loadSessions();
      },
      error: (err: HttpErrorResponse) => {
        this.errorMessage = serverMessage(err, 'The session could not be deleted.');
        // The message sits above the form, far from the list's delete button
        window.scrollTo({ top: 0, behavior: 'smooth' });
      }
    });
  }

  getRoomName(roomId: number | null | undefined): string {
    if (!roomId) return 'No Room';
    const room = this.rooms.find(r => r.room_id == roomId); // Use == for type coercion
    return room ? room.name : `Room ${roomId}`;
  }
}
