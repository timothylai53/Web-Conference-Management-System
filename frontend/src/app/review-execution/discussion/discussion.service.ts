import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

/** One message in a paper's discussion, as the API returns it. */
export interface DiscussionMessage {
  discussion_id: number;
  paper_id: number;
  participant_id: number;
  participant_name: string;
  message: string;
  posted_at: string;
}

@Injectable({
  providedIn: 'root'
})
export class DiscussionService {

  private http = inject(HttpClient);
  private API = `${environment.apiUrl}/discussions`;

  /** The paper's thread, oldest first. Only the Chair and the paper's reviewers may read it. */
  getMessages(paperId: number): Observable<DiscussionMessage[]> {
    return this.http.get<DiscussionMessage[]>(`${this.API}/paper/${paperId}`);
  }

  /** The server records who posted and when. */
  sendMessage(paperId: number, message: string): Observable<DiscussionMessage> {
    return this.http.post<DiscussionMessage>(this.API, { paper_id: paperId, message });
  }
}
