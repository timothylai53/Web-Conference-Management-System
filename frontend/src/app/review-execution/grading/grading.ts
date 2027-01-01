import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';

import { MatCardModule } from '@angular/material/card';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { environment } from '../../../environments/environment';
import { FileDownloadService } from '../../services/file-download.service';
import { Paper } from '../../paper-submission/paper-submission.service';
import { serverMessage } from '../../shared/server-message';

interface Assignment {
  assignment_id: number;
  paper_id: number;
  reviewer_id: number;
  status?: string;
}

@Component({
  standalone: true,
  selector: 'app-grading',
  imports: [
    CommonModule,
    FormsModule,
    RouterModule,
    MatCardModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatFormFieldModule
  ],
  templateUrl: './grading.html',
  styleUrls: ['./grading.css']
})
export class GradingComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  /** Why something on this page didn't work, shown under the header. */
  errorMessage = '';
  private http = inject(HttpClient);
  private files = inject(FileDownloadService);


  // =====================
  // ROUTE PARAM
  // =====================
  assignmentId!: number;

  // =====================
  // ASSIGNMENT & PAPER DATA
  // =====================
  assignment: Assignment | null = null;
  paper: Paper | null = null;
  loading = false;

  // =====================
  // SCORING
  // =====================
  // Replaced by the criteria the Chair set up (GET /score-criteria); each is scored 0-10
  scoreCriteria: { criterion_id?: number; name: string; score: number }[] = [
    { name: 'Originality', score: 0 },
    { name: 'Technical Quality', score: 0 },
    { name: 'Clarity', score: 0 },
    { name: 'Significance', score: 0 }
  ];

  overallScore = 0;
  confidence?: number;

  // =====================
  // COMMENTS
  // =====================
  commentsToAuthor = '';
  commentsToChair = '';
  recommendation = '';

  ngOnInit(): void {
    this.assignmentId = Number(
      this.route.snapshot.paramMap.get('assignmentId')
    );

    this.loadCriteria();
    this.loadAssignmentDetails();
  }

  loadCriteria(): void {
    this.http.get<{ criterion_id: number; name: string }[]>(`${environment.apiUrl}/score-criteria`).subscribe({
      next: (criteria) => {
        if (criteria.length > 0) {
          this.scoreCriteria = criteria.map(c => ({ criterion_id: c.criterion_id, name: c.name, score: 0 }));
          this.calculateOverallScore();
        }
      },
      error: (err) => console.error('Error loading score criteria:', err)
    });
  }

  // =====================
  // AUTO-CALCULATE OVERALL SCORE
  // =====================
  calculateOverallScore(): void {
    // The criteria (each 0-10) as a percentage of their maximum, so 0-100 however many there are
    const total = this.scoreCriteria.reduce((sum, c) => sum + (c.score || 0), 0);
    const maximum = this.scoreCriteria.length * 10;
    this.overallScore = maximum === 0 ? 0 : Math.round(total / maximum * 100);
  }

  onScoreChange(): void {
    this.calculateOverallScore();
  }

  // =====================
  // FILE DOWNLOAD
  // =====================
  downloadPaper(): void {
    if (this.paper?.submission_file) {
      this.files.save(this.paper.submission_file).subscribe({
        error: () => this.errorMessage = 'Could not download the paper.'
      });
    }
  }

  // =====================
  // LOAD ASSIGNMENT & PAPER
  // =====================
  loadAssignmentDetails(): void {
    this.loading = true;

    // Get assignment details
    this.http.get<Assignment>(`${environment.apiUrl}/review-assignments/${this.assignmentId}`)
      .subscribe({
        next: (assignment) => {
          this.assignment = assignment;

          // Load paper details
          if (assignment.paper_id) {
            this.http.get<Paper>(`${environment.apiUrl}/papers/${assignment.paper_id}`)
              .subscribe({
                next: (paper) => {
                  this.paper = paper;
                  this.loading = false;
                },
                error: (err) => {
                  console.error('Error loading paper:', err);
                  this.loading = false;
                }
              });
          }
        },
        error: () => {
          this.loading = false;
          this.errorMessage = 'Failed to load assignment details';
        }
      });
  }

  // =====================
  // SUBMIT REVIEW
  // =====================
  // =====================
  submitReview(): void {
    if (!this.recommendation) {
      this.errorMessage = 'Please select a recommendation before submitting';
      return;
    }
    this.errorMessage = '';

    const payload = {
      assignment_id: this.assignmentId,
      reviewer_id: this.assignment?.reviewer_id,
      overall_score: this.overallScore,
      comments_to_author: this.commentsToAuthor,
      comments_to_chair: this.commentsToChair,
      recommendation: this.recommendation,
      confidence: this.confidence ?? null,
      // Stored per criterion alongside the review; criteria the server doesn't know are left out
      scores: this.scoreCriteria
        .filter(c => c.criterion_id != null)
        .map(c => ({ criterion_id: c.criterion_id, score: c.score || 0 })),
      round_number: 1,
      reviewed_at: new Date()
    };

    this.http.post(`${environment.apiUrl}/reviews`, payload)
      .subscribe({
        // The dashboard shows the message, since this page is left
        next: () => this.router.navigate(['/review-execution/dashboard'], { state: { message: 'Review submitted' } }),
        error: (err: HttpErrorResponse) => {
          this.errorMessage = serverMessage(err, 'Failed to submit review. Please try again.');
        }
      });
  }
}

