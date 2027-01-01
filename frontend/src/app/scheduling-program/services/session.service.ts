import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../environments/environment';
import { Session } from '../schedule.model';

@Injectable({
  providedIn: 'root'
})
export class SessionService {
  private http = inject(HttpClient);


  private api = `${environment.apiUrl}/sessions`;

  getSessions() {
    return this.http.get<Session[]>(this.api);
  }

  addSession(session: Partial<Session>) {
    return this.http.post<Session>(this.api, session);
  }

  updateSession(id: number, session: Partial<Session>) {
    return this.http.put<Session>(`${this.api}/${id}`, session);
  }

  deleteSession(id: number) {
    return this.http.delete(`${this.api}/${id}`);
  }
}
