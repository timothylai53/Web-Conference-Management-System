import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, BehaviorSubject } from 'rxjs';
import { tap } from 'rxjs/operators';
import { environment } from '../../environments/environment';

export interface User {
  user_id?: number;
  first_name: string;
  last_name: string;
  email: string;
  affiliation?: string;
  country?: string;
  orcid?: string;
  role?: string;
}

/** What `/api/auth/login` answers. */
export interface LoginResponse {
  user: User;
  token?: string;
}

/** The sign-up fields `/api/auth/register` takes. */
export type Registration = Partial<User> & { password_hash: string };

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private http = inject(HttpClient);

  static readonly TOKEN_KEY = 'authToken';
  private readonly API_URL = `${environment.apiUrl}`;
  private currentUserSubject = new BehaviorSubject<User | null>(null);
  public currentUser$ = this.currentUserSubject.asObservable();

  constructor() {
    // Load user from localStorage on service initialization
    const storedUser = localStorage.getItem('currentUser');
    if (storedUser) {
      this.currentUserSubject.next(JSON.parse(storedUser));
    }
  }

  login(email: string, password: string): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${this.API_URL}/auth/login`, { email, password })
      .pipe(
        tap(response => {
          if (response && response.user) {
            this.loginSuccess(response.user, response.token);
          }
        })
      );
  }

  /**
   * Asks the server who is logged in now. The server reads the role afresh on every request, so
   * this brings the page (menus, home page) up to date with a role the Admin changed since login.
   */
  refreshUser(): Observable<LoginResponse> {
    return this.http.get<LoginResponse>(`${this.API_URL}/auth/me`)
      .pipe(
        tap(response => {
          if (response && response.user) {
            this.loginSuccess(response.user, response.token);
          }
        })
      );
  }

  register(userData: Registration): Observable<{ user: User }> {
    return this.http.post<{ user: User }>(`${this.API_URL}/auth/register`, userData)
      .pipe(
        tap(response => {
          if (response && response.user) {
            localStorage.setItem('currentUser', JSON.stringify(response.user));
            this.currentUserSubject.next(response.user);
          }
        })
      );
  }

  logout(): void {
    localStorage.removeItem('currentUser');
    localStorage.removeItem(AuthService.TOKEN_KEY);
    this.currentUserSubject.next(null);
  }

  getCurrentUser(): User | null {
    return this.currentUserSubject.value;
  }

  isLoggedIn(): boolean {
    return this.currentUserSubject.value !== null;
  }

  // The token from /auth/login is sent with every API call by authInterceptor
  getToken(): string | null {
    return localStorage.getItem(AuthService.TOKEN_KEY);
  }

  loginSuccess(user: User, token?: string): void {
    if (token) {
      localStorage.setItem(AuthService.TOKEN_KEY, token);
    }
    localStorage.setItem('currentUser', JSON.stringify(user));
    this.currentUserSubject.next(user);
  }

  updateUser(user: User): void {
    localStorage.setItem('currentUser', JSON.stringify(user));
    this.currentUserSubject.next(user);
  }

  updateUserProfile(userId: number, userData: Partial<User>): Observable<User> {
    return this.http.put<User>(`${this.API_URL}/users/${userId}`, userData)
      .pipe(
        tap(response => {
          if (response) {
            localStorage.setItem('currentUser', JSON.stringify(response));
            this.currentUserSubject.next(response);
          }
        })
      );
  }
}
