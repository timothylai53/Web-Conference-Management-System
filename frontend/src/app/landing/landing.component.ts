import { Component, inject } from '@angular/core';

import { Router, RouterModule } from '@angular/router';
import { AuthService } from '../services/auth.service';

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [RouterModule],
  templateUrl: './landing.component.html',
  styleUrls: ['./landing.component.css']
})
export class LandingComponent {
  private router = inject(Router);
  private authService = inject(AuthService);


  navigateToAuth(): void {
    this.router.navigate(['/auth']);
  }

  navigateToConferences(): void {
    this.router.navigate(['/conference']);
  }

  navigateToReviewerApplication(): void {
    this.router.navigate(['/reviewer-registration']);
  }

  isLoggedIn(): boolean {
    return this.authService.getCurrentUser() !== null;
  }
}
