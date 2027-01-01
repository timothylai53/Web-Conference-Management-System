import { Component, ChangeDetectorRef, inject } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpClient } from '@angular/common/http';

import { AuthService, LoginResponse, User } from '../services/auth.service';
import { environment } from '../../environments/environment';

@Component({
  selector: 'app-auth',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './auth.html',
  styleUrls: ['./auth.css']
})
export class AuthComponent {
  private router = inject(Router);
  private http = inject(HttpClient);
  private cd = inject(ChangeDetectorRef);
  private authService = inject(AuthService);


  isRegister = false;
  errorMessage = '';
  showError = false;
  /** Shown above the login form once an account has been created. */
  successMessage = '';

  // ---------- LOGIN MODEL ----------
  loginObj = {
    email: '',
    password: ''
  };

  // ---------- REGISTER MODEL ----------
  registerObj = {
    firstName: '',
    lastName: '',
    email: '',
    password: '',
    affiliation: '',
    country: ''
  };

  // ================= LOGIN =================
  onLogin(): void {

    if (!this.loginObj.email || !this.loginObj.password) {
      this.errorMessage = 'Please fill in all fields.';
      this.triggerError();
      return;
    }

    this.showError = false;

    this.http.post<LoginResponse | User | null>(`${environment.apiUrl}/auth/login`, this.loginObj)
      .subscribe({
        next: (res) => {


          // 🔥 Support BOTH formats:
          // { user: {...} } OR { ...user }
          const user = res && 'user' in res ? res.user : res;
          const token = res && 'token' in res ? res.token : undefined;

          if (user && (user.email || user.user_id)) {

            // Save login state
            this.authService.loginSuccess(user, token);

            // Role-based redirect
            const role = user.role;

            if (role === 'Admin' || role === 'Chair') {
              this.router.navigate(['/conference']);
            } else if (role === 'Reviewer') {
              this.router.navigate(['/review-execution']);
            } else {
              this.router.navigate(['/paper-submission']); // Author / default
            }

          } else {
            this.errorMessage = 'Invalid response from server';
            this.triggerError();
          }
        },
        error: (err) => {
          if (err.status === 401) {
            this.errorMessage = 'Invalid email or password';
          } else {
            this.errorMessage = 'Server connection failed (Is Backend running?)';
          }
          this.triggerError();
        }
      });
  }

  // ================= REGISTER =================
  onRegister(): void {

    if (!this.registerObj.email || !this.registerObj.password || !this.registerObj.firstName) {
      this.errorMessage = 'Please fill in required fields.';
      this.triggerError();
      return;
    }

    this.showError = false;

    // Frontend -> Backend mapping
    const dbUser = {
      first_name: this.registerObj.firstName,
      last_name: this.registerObj.lastName,
      email: this.registerObj.email,
      password_hash: this.registerObj.password,
      affiliation: this.registerObj.affiliation,
      country: this.registerObj.country,
      category: 'student',
      is_email_verified: false
    };

    this.http.post(`${environment.apiUrl}/auth/register`, dbUser)
      .subscribe({
        next: () => {
          this.successMessage = 'Account created. Please sign in.';
          this.loginObj.email = this.registerObj.email;

          // Reset form
          this.registerObj = {
            firstName: '',
            lastName: '',
            email: '',
            password: '',
            affiliation: '',
            country: ''
          };

          this.isRegister = false;
          this.cd.detectChanges();
        },
        error: (err) => {
          console.error('Registration Error:', err);
          this.errorMessage = err.error?.message || 'Registration Failed. Email might be taken.';
          this.triggerError();
        }
      });
  }

  // ================= ERROR HANDLER =================
  private triggerError(): void {
    this.showError = true;
    this.cd.detectChanges();

    setTimeout(() => {
      this.showError = false;
      this.cd.detectChanges();
    }, 4000);
  }
}
