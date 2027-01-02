import { Component, OnInit, inject } from '@angular/core';

import { RouterModule } from '@angular/router';
import { SessionService } from '../services/session.service';
import { RoomService } from '../services/room.service';
import { Room, Session, WeekDay } from '../schedule.model';

@Component({
  selector: 'app-schedule-view',
  standalone: true,
  imports: [RouterModule],
  templateUrl: './schedule-view.component.html',
  styleUrls: ['./schedule-view.component.css'],
  providers: [SessionService, RoomService]
})
export class ScheduleViewComponent implements OnInit {
  private sessionService = inject(SessionService);
  private roomService = inject(RoomService);


  sessions: Session[] = [];
  rooms: Room[] = [];
  currentWeekStart: Date = new Date();
  weekDays: WeekDay[] = [];
  timeSlots: string[] = [];

  constructor() {
    this.initializeWeek();
    this.generateTimeSlots();
  }

  ngOnInit(): void {
    this.loadRooms();
    this.loadSessions();
  }

  initializeWeek() {
    this.currentWeekStart = this.mondayOf(new Date());
    this.generateWeekDays();
  }

  private mondayOf(date: Date): Date {
    const monday = new Date(date);
    const dayOfWeek = monday.getDay();
    monday.setDate(monday.getDate() - dayOfWeek + (dayOfWeek === 0 ? -6 : 1));
    return monday;
  }

  /** This week if anything is on, otherwise the week of the next session (or of the last one, when all are over). */
  private showWeekWithSessions() {
    this.initializeWeek();
    if (this.weekDays.some(d => this.getSessionsForDay(d.fullDate).length > 0)) return;
    const sessions = this.sessions
      .filter(s => !isNaN(new Date(s.start_time).getTime()))
      .sort((a, b) => new Date(a.start_time).getTime() - new Date(b.start_time).getTime());
    if (sessions.length === 0) return;
    const now = Date.now();
    const next = sessions.find(s => new Date(s.end_time || s.start_time).getTime() >= now) ?? sessions[sessions.length - 1];
    this.currentWeekStart = this.mondayOf(new Date(next.start_time));
    this.generateWeekDays();
  }

  generateWeekDays() {
    this.weekDays = [];
    const days = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
    for (let i = 0; i < 7; i++) {
      const date = new Date(this.currentWeekStart);
      date.setDate(this.currentWeekStart.getDate() + i);
      this.weekDays.push({
        name: days[i],
        date: date.getDate(),
        fullDate: date
      });
    }
  }

  generateTimeSlots() {
    this.timeSlots = [];
    for (let hour = 8; hour <= 20; hour++) {
      this.timeSlots.push(`${hour.toString().padStart(2, '0')}:00`);
    }
  }

  getWeekRange(): string {
    const endDate = new Date(this.currentWeekStart);
    endDate.setDate(this.currentWeekStart.getDate() + 6);
    const options: Intl.DateTimeFormatOptions = { month: 'short', day: 'numeric', year: 'numeric' };
    return `${this.currentWeekStart.toLocaleDateString('en-US', options)} - ${endDate.toLocaleDateString('en-US', options)}`;
  }

  previousWeek() {
    this.currentWeekStart.setDate(this.currentWeekStart.getDate() - 7);
    this.generateWeekDays();
  }

  nextWeek() {
    this.currentWeekStart.setDate(this.currentWeekStart.getDate() + 7);
    this.generateWeekDays();
  }

  loadRooms() {
    this.roomService.getRooms().subscribe(data => {
      this.rooms = data;
    });
  }

  loadSessions() {
    this.sessionService.getSessions().subscribe(data => {
      this.sessions = data;
      this.showWeekWithSessions();
    });
  }

  getRoomName(roomId: number | null | undefined): string {
    if (!roomId) return 'No Room';
    const room = this.rooms.find(r => r.room_id == roomId);
    return room ? room.name : `Room ${roomId}`;
  }

  getSessionsForDay(date: Date): Session[] {
    return this.sessions.filter(s => {
      const sessionDate = new Date(s.start_time);
      return sessionDate.toDateString() === date.toDateString();
    }).sort((a, b) => {
      return new Date(a.start_time).getTime() - new Date(b.start_time).getTime();
    });
  }

  formatTime(dateTime: string): string {
    const date = new Date(dateTime);
    return date.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', hour12: true });
  }
}
