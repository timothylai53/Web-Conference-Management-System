import { Component, HostListener, OnInit, inject } from '@angular/core';

import { RouterModule, Router } from '@angular/router';
import { AuthService, User } from '../../services/auth.service';

@Component({
  selector: 'app-header',
  standalone: true,
  imports: [RouterModule],
  templateUrl: './header.component.html',
  styleUrl: './header.component.css'
})
export class HeaderComponent implements OnInit {
  private authService = inject(AuthService);
  private router = inject(Router);

  isLoggedIn = false;
  isAdmin = false;
  isReviewer = false;
  isChair = false;
  userRole = 'User';
  userName = '';
  /** On narrow screens the links sit behind a menu button. */
  menuOpen = false;

  ngOnInit() {
    // Subscribe to auth changes
    this.authService.currentUser$.subscribe((user: User | null) => {
      this.isLoggedIn = !!user;
      if (user) {
        this.userName = `${user.first_name} ${user.last_name}`;
        this.userRole = user.role || 'User';
        this.isAdmin = user.role === 'Admin';
        this.isReviewer = user.role === 'Reviewer';
        this.isChair = user.role === 'Chair';
      } else {
        this.userName = '';
        this.userRole = 'User';
        this.isAdmin = false;
        this.isReviewer = false;
        this.isChair = false;
      }
    });
  }

  toggleMenu() {
    this.menuOpen = !this.menuOpen;
  }

  @HostListener('document:keydown.escape')
  closeMenu() {
    this.menuOpen = false;
  }

  logout() {
    this.authService.logout();
    this.router.navigate(['/']);
  }

  navigateHome() {
    // Always navigate to landing page when clicking logo
    this.router.navigate(['/']);
  }

  getHomeRoute(): string {
    // Navigate to appropriate home page based on role
    if (this.isAdmin) {
      return '/conference';
    } else if (this.isReviewer) {
      return '/review-execution';
    } else if (this.isChair) {
      return '/conference';
    } else {
      // Author or default
      return '/paper-submission';
    }
  }
}
