import { Component, OnInit, inject } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';

import { RoomService } from '../services/room.service';
import { Room } from '../schedule.model';

@Component({
  selector: 'app-room-manager',
  standalone: true,
  imports: [FormsModule, RouterModule],
  templateUrl: './room-manager.component.html',
  styleUrls: ['../schedule-view/schedule-view.component.css'],
  providers: [RoomService]
})
export class RoomManagerComponent implements OnInit {
  private roomService = inject(RoomService);


  rooms: Room[] = [];
  room: Partial<Room> = {};
  errorMessage = '';

  ngOnInit(): void {
    this.loadRooms();
  }

  loadRooms() {
    this.roomService.getRooms().subscribe(data => {
      this.rooms = data;
    });
  }

  saveRoom() {
    const save = this.room.room_id
      ? this.roomService.updateRoom(this.room.room_id, this.room)
      : this.roomService.addRoom(this.room);
    save.subscribe({
      next: () => {
        this.errorMessage = '';
        this.room = {};
        this.loadRooms();
      },
      error: (e) => this.showError(e, 'Could not save the room.')
    });
  }

  editRoom(room: Room) {
    this.room = { ...room };
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  deleteRoom(id: number) {
    this.roomService.deleteRoom(id).subscribe({
      next: () => {
        this.errorMessage = '';
        this.loadRooms();
      },
      error: (e) => {
        this.showError(e, 'Could not delete the room.');
        // The message sits above the form, far from the list's delete button
        window.scrollTo({ top: 0, behavior: 'smooth' });
      }
    });
  }

  // The server explains why it refused, e.g. a room still used by sessions
  private showError(e: { error?: { message?: string } }, fallback: string) {
    this.errorMessage = e.error?.message || fallback;
  }
}
