import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export interface ReviewAssignment {
  assignmentId: number;
  paperId: number;
  paperTitle: string;
  reviewerId: number;
  assignedAt: string;
  dueDate: string;
  status: string;
}

@Injectable({
  providedIn: 'root'
})
export class ReviewerService {

  private baseUrl = `${environment.apiUrl}/reviewers`;

  constructor(private http: HttpClient) {}

  getAssignmentsByReviewer(reviewerId: number): Observable<ReviewAssignment[]> {
    return this.http.get<ReviewAssignment[]>(
      `${this.baseUrl}/${reviewerId}/assignments`
    );
  }
}
