import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface ReviewPayload {
  assignmentId: number;
  reviewerId: number;
  overallScore: number;
  recommendation: string;
  commentsToAuthor: string;
  commentsToChair: string;
  roundNumber: number;
}

@Injectable({
  providedIn: 'root'
})
export class ReviewService {
  private http = inject(HttpClient);


  private API = `${environment.apiUrl}/reviews`;

  submitReview(payload: ReviewPayload): Observable<any> {
    return this.http.post(`${this.API}/submit`, payload);
  }

  getReviewByAssignment(assignmentId: number): Observable<any> {
    return this.http.get(`${this.API}?assignmentId=${assignmentId}`);
  }
}
