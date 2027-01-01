import { Component, OnInit, inject } from '@angular/core';
import { CommonModule, Location } from '@angular/common';
import { Router, RouterModule } from '@angular/router';
import { HttpClient } from '@angular/common/http';

import { MatCardModule } from '@angular/material/card';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';

import { ReviewerService, ReviewAssignment } from '../reviewer.service';
import { AuthService } from '../../services/auth.service';
import { environment } from '../../../environments/environment';
import { AssignmentStatus, isStatus, statusLabel } from '../../shared/status';

@Component({
  selector: 'app-reviewer-dashboard',
  standalone: true,
  imports: [
    CommonModule,
    RouterModule,
    MatCardModule,
    MatTableModule,
    MatButtonModule
  ],
  templateUrl: './reviewer-dashboard.html',
  styleUrls: ['./reviewer-dashboard.css'],
  providers: [ReviewerService]
})
export class ReviewerDashboardComponent implements OnInit {
  private reviewerService = inject(ReviewerService);
  private authService = inject(AuthService);
  private http = inject(HttpClient);
  private router = inject(Router);

  /** Sent along by the page that opened this one, e.g. "Review submitted" (kept in the history entry). */
  readonly message: string = (inject(Location).getState() as { message?: string } | null)?.message ?? '';

  readonly AssignmentStatus = AssignmentStatus;
  readonly isStatus = isStatus;
  readonly statusLabel = statusLabel;


  papers: ReviewAssignment[] = [];
  displayedColumns = ['paperTitle', 'status', 'dueDate', 'action'];
  currentUserId = 0;

  ngOnInit(): void {
    // Get current user from auth service
    this.authService.currentUser$.subscribe(user => {
      if (user && user.user_id) {
        this.currentUserId = user.user_id;
        // Get reviewer profile to find reviewer_id
        this.getReviewerIdAndLoadAssignments();
      }
    });
  }

  getReviewerIdAndLoadAssignments(): void {
    // Find reviewer record by user_id
    this.http.get<{ reviewer_id: number; user_id: number }[]>(`${environment.apiUrl}/reviewers`).subscribe({
      next: (reviewers) => {
        const reviewer = reviewers.find(r => r.user_id === this.currentUserId);
        if (reviewer && reviewer.reviewer_id) {
          this.loadAssignments(reviewer.reviewer_id);
        } else {
          console.error('No reviewer profile found for user:', this.currentUserId);
        }
      },
      error: (err) => console.error('Error fetching reviewers:', err)
    });
  }

  loadAssignments(reviewerId: number): void {
    this.reviewerService.getAssignmentsByReviewer(reviewerId)
      .subscribe({
        next: (data) => {
          this.papers = data;
        },
        error: (err) => {
          console.error('Failed to load assignments', err);
        }
      });
  }

  reviewPaper(assignmentId: number): void {
    this.router.navigate(['/review-execution/grading', assignmentId]);
  }

  discussPaper(paperId: number): void {
    this.router.navigate(['/review-execution/discussion', paperId]);
  }
}
