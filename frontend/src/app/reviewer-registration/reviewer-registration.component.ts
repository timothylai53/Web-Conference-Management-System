import { Component, inject } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

@Component({
  selector: 'app-reviewer-registration',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './reviewer-registration.component.html',
  styleUrls: ['./reviewer-registration.component.css']
})
export class ReviewerRegistrationComponent {
  private http = inject(HttpClient);
  private router = inject(Router);


  reviewerData = {
    first_name: '',
    last_name: '',
    email: '',
    password_hash: '',
    confirmPassword: '',
    affiliation: '',
    country: '',
    orcid: '',
    expertise_area: '',
    max_papers: 5,
    bio: ''
  };

  showError = false;
  errorMessage = '';
  isSubmitting = false;
  /** The application went through; the form is replaced by a confirmation. */
  submitted = false;

  onSubmit(): void {
    // Validation
    if (!this.reviewerData.first_name || !this.reviewerData.last_name ||
        !this.reviewerData.email || !this.reviewerData.password_hash ||
        !this.reviewerData.expertise_area) {
      this.showErrorMsg('Please fill in all required fields');
      return;
    }

    if (this.reviewerData.password_hash !== this.reviewerData.confirmPassword) {
      this.showErrorMsg('Passwords do not match');
      return;
    }

    if (this.reviewerData.password_hash.length < 6) {
      this.showErrorMsg('Password must be at least 6 characters');
      return;
    }

    this.showError = false;
    this.isSubmitting = true;

    // Prepare data (remove confirmPassword)
    const { confirmPassword, ...applicationData } = this.reviewerData;

    this.http.post(`${environment.apiUrl}/reviewer-applications/submit`, applicationData)
      .subscribe({
        next: () => {
          this.submitted = true;
          this.isSubmitting = false;
        },
        error: (err) => {
          console.error('Application error:', err);
          this.showErrorMsg(err.error?.message || 'Failed to submit application');
          this.isSubmitting = false;
        }
      });
  }

  /** Shows the reason above the form until the next try (it used to vanish after 5 s). */
  private showErrorMsg(msg: string): void {
    this.errorMessage = msg;
    this.showError = true;
  }

  goBack(): void {
    this.router.navigate(['/']);
  }
}
