import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../environments/environment';
import { Room } from '../schedule.model';

@Injectable({
  providedIn: 'root'
})
export class RoomService {
  private http = inject(HttpClient);


  private api = `${environment.apiUrl}/rooms`;

  getRooms() {
    return this.http.get<Room[]>(this.api);
  }

  addRoom(room: Partial<Room>) {
    return this.http.post<Room>(this.api, room);
  }

  updateRoom(id: number, room: Partial<Room>) {
    return this.http.put<Room>(`${this.api}/${id}`, room);
  }

  deleteRoom(id: number) {
    return this.http.delete(`${this.api}/${id}`);
  }
}
