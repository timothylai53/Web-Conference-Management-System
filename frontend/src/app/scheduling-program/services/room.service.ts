import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../environments/environment';

@Injectable({
  providedIn: 'root'
})
export class RoomService {
  private http = inject(HttpClient);


  private api = `${environment.apiUrl}/rooms`;

  getRooms() {
    return this.http.get<any[]>(this.api);
  }

  addRoom(room: any) {
    return this.http.post(this.api, room);
  }

  updateRoom(id: number, room: any) {
    return this.http.put(`${this.api}/${id}`, room);
  }

  deleteRoom(id: number) {
    return this.http.delete(`${this.api}/${id}`);
  }
}
