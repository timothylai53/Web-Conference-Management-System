import { Injectable, inject } from '@angular/core';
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
  private http = inject(HttpClient);


  private baseUrl = `${environment.apiUrl}/reviewers`;

  getAssignmentsByReviewer(reviewerId: number): Observable<ReviewAssignment[]> {
    return this.http.get<ReviewAssignment[]>(
      `${this.baseUrl}/${reviewerId}/assignments`
    );
  }
}
