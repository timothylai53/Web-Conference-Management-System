import { Component, OnInit, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { environment } from '../../environments/environment';
import { AssignmentStatus, PaperStatus, isStatus, statusLabel, statusTone } from '../shared/status';
import { Paper } from '../paper-submission/paper-submission.service';
import { serverMessage } from '../shared/server-message';

interface ReviewerProfile {
  reviewer_id: number;
  user_id?: number;
  expertise_area?: string;
  max_papers: number;
  user?: { first_name: string; last_name: string; email?: string } | null;
}

interface Assignment {
  assignment_id: number;
  paper_id: number;
  reviewer_id: number;
  assigned_at?: string;
  due_date?: string;
  status: string;
}

/** A paper row, with the reviewer picked in its drop-down. */
type SetupPaper = Paper & { paper_id: number; selectedReviewerId?: number | null };

@Component({
  selector: 'app-review-setup',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './review-setup.component.html',
  styleUrls: ['./review-setup.component.css']
})
export class ReviewSetupComponent implements OnInit {
  private http = inject(HttpClient);

  readonly statusLabel = statusLabel;
  readonly tone = statusTone;

  /** What the last action did, or why it didn't happen, shown at the top of the page. */
  message = '';
  errorMessage = '';

  reviewers: ReviewerProfile[] = [];
  papers: SetupPaper[] = [];
  assignments: Assignment[] = [];
  /** Every paper, so assignments of papers already decided still show their title. */
  private allPapers: SetupPaper[] = [];

  ngOnInit(): void {
    this.loadReviewers();
    this.loadPapers();
    this.loadAssignments();
  }

  loadReviewers() {
    this.http.get<ReviewerProfile[]>(`${environment.apiUrl}/reviewers`)
      .subscribe({
        next: (data) => {
          this.reviewers = data;
        },
        error: (err) => console.error('Error loading reviewers:', err)
      });
  }

  loadPapers() {
    this.http.get<SetupPaper[]>(`${environment.apiUrl}/papers`)
      .subscribe({
        next: (data) => {
          this.allPapers = data;
          // Filter only submitted papers
          this.papers = data.filter(p => isStatus(p.status, PaperStatus.SUBMITTED) || isStatus(p.status, PaperStatus.UNDER_REVIEW));
        },
        error: (err) => console.error('Error loading papers:', err)
      });
  }

  loadAssignments() {
    this.http.get<Assignment[]>(`${environment.apiUrl}/review-assignments`)
      .subscribe({
        next: (data) => {
          this.assignments = data;
        },
        error: (err) => console.error('Error loading assignments:', err)
      });
  }

  getAssignmentCount(paperId: number): number {
    return this.assignments.filter(a => a.paper_id === paperId).length;
  }

  getReviewerAssignmentCount(reviewerId: number): number {
    return this.assignments.filter(a => a.reviewer_id === reviewerId).length;
  }

  isReviewerOverloaded(reviewer: ReviewerProfile): boolean {
    const count = this.getReviewerAssignmentCount(reviewer.reviewer_id);
    return count >= reviewer.max_papers;
  }

  getPaperTitle(paperId: number): string {
    const paper = this.allPapers.find(p => p.paper_id === paperId) ?? this.papers.find(p => p.paper_id === paperId);
    return paper ? paper.title : `Paper #${paperId}`;
  }

  getReviewerName(reviewerId: number): string {
    const reviewer = this.reviewers.find(r => r.reviewer_id === reviewerId);
    if (reviewer && reviewer.user) {
      return `${reviewer.user.first_name} ${reviewer.user.last_name}`;
    }
    return `Reviewer #${reviewerId}`;
  }

  /** Nobody reviews their own paper (the server refuses it too). */
  reviewersFor(paper: SetupPaper): ReviewerProfile[] {
    return this.reviewers.filter(r => r.user_id == null || r.user_id !== paper.submitted_by);
  }

  /** Once the review is in, the assignment stays: the review belongs to it. */
  canRemove(assignment: Assignment): boolean {
    return !isStatus(assignment.status, AssignmentStatus.REVIEWED);
  }

  isAlreadyAssigned(paperId: number, reviewerId: number): boolean {
    // Only check for active (Pending or In Progress) assignments
    // Allow reassignment if previous assignment was Completed (paper was reviewed and potentially rejected/resubmitted)
    return this.assignments.some(
      a => a.paper_id === paperId &&
           a.reviewer_id === reviewerId &&
           isStatus(a.status, AssignmentStatus.PENDING)
    );
  }

  assignReviewerToPaper(paper: SetupPaper) {
    if (!paper.selectedReviewerId) {
      this.showError('Please select a reviewer');
      return;
    }

    const selectedReviewer = this.reviewers.find(r => r.reviewer_id === paper.selectedReviewerId);

    if (!selectedReviewer) {
      this.showError('Invalid reviewer selection');
      return;
    }

    if (this.isReviewerOverloaded(selectedReviewer)) {
      this.showError('This reviewer has reached their maximum paper capacity');
      return;
    }

    if (this.isAlreadyAssigned(paper.paper_id, paper.selectedReviewerId)) {
      this.showError('This reviewer is already assigned to this paper');
      return;
    }

    const payload = {
      paper_id: paper.paper_id,
      reviewer_id: paper.selectedReviewerId,
      assigned_at: new Date().toISOString(),
      due_date: new Date(Date.now() + 14 * 24 * 60 * 60 * 1000).toISOString(), // 14 days from now
      status: AssignmentStatus.PENDING
    };

    this.http.post(`${environment.apiUrl}/review-assignments`, payload)
      .subscribe({
        next: () => {
          const reviewerName = selectedReviewer.user?.first_name || 'Reviewer';
          this.showMessage(`Assigned "${paper.title}" to ${reviewerName}`);

          // Update paper status to Under Review
          this.updatePaperStatus(paper.paper_id, PaperStatus.UNDER_REVIEW);

          // Reload assignments
          this.loadAssignments();

          // Clear selection
          paper.selectedReviewerId = null;
        },
        error: (err: HttpErrorResponse) => {
          this.showError(serverMessage(err, 'Failed to assign reviewer. Please try again.'));
        }
      });
  }

  updatePaperStatus(paperId: number, status: string) {
    const paper = this.papers.find(p => p.paper_id === paperId);
    if (paper) {
      paper.status = status;
      this.http.put(`${environment.apiUrl}/papers/${paperId}`, { ...paper, status })
        .subscribe({ error: (err) => console.error('Error updating paper status:', err) });
    }
  }

  removeAssignment(assignmentId: number) {
    if (!confirm('Are you sure you want to remove this assignment?')) {
      return;
    }

    this.http.delete(`${environment.apiUrl}/review-assignments/${assignmentId}`)
      .subscribe({
        next: () => {
          this.showMessage('Assignment removed');
          this.loadAssignments();
        },
        error: (err: HttpErrorResponse) => {
          this.showError(serverMessage(err, 'Failed to remove assignment'));
        }
      });
  }

  private showMessage(text: string) {
    this.message = text;
    this.errorMessage = '';
  }

  private showError(text: string) {
    this.errorMessage = text;
    this.message = '';
  }
}
