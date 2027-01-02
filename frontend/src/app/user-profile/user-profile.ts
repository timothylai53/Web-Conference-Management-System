import { Component, OnInit, ChangeDetectorRef, inject } from '@angular/core';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule } from '@angular/forms';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Router, RouterModule } from '@angular/router';
import { AuthService, User } from '../services/auth.service';
import { environment } from '../../environments/environment';
import { serverMessage } from '../shared/server-message';

@Component({
  selector: 'app-user-profile',
  templateUrl: './user-profile.html',
  styleUrls: ['./user-profile.css'],
  standalone: true,
  imports: [ReactiveFormsModule, RouterModule]
})
export class UserProfileComponent implements OnInit {
  private fb = inject(FormBuilder);
  private http = inject(HttpClient);
  private router = inject(Router);
  private cd = inject(ChangeDetectorRef);
  authService = inject(AuthService);

  /** Why the last save failed, shown next to the Save button. */
  errorMessage = '';

  // Public so the template can use them
  public profileForm!: FormGroup;
  public currentUser: User | null = null;
  public showSuccess = false;

  ngOnInit(): void {
    const user = localStorage.getItem('currentUser');
    if (user) {
      this.currentUser = JSON.parse(user);
      this.initForm();
    }
  }

  public initForm(): void {
    // One control per formControlName in the template
    this.profileForm = this.fb.group({
      first_name: [this.currentUser?.first_name || '', Validators.required],
      last_name: [this.currentUser?.last_name || '', Validators.required],
      email: [this.currentUser?.email || '', [Validators.required, Validators.email]],
      affiliation: [this.currentUser?.affiliation || ''],
      country: [this.currentUser?.country || ''],
      orcid: [this.currentUser?.orcid || '']
    });
    // "Up to date" stops being true as soon as something is edited again
    this.profileForm.valueChanges.subscribe(() => this.showSuccess = false);
  }

  public onUpdate(): void {
    const user = this.currentUser;
    if (this.profileForm.invalid || !user) return;

    // Send only the edited fields; the backend keeps everything else (including the password)
    const updatedData = this.profileForm.value;

    this.http.put<User>(`${environment.apiUrl}/users/${user.user_id}`, updatedData).subscribe({
      next: (res) => {
        // The users endpoint has no role field, so keep the role from the login session
        const savedUser = { ...user, ...res, role: user.role };

        // 1. Tell AuthService so the header and other pages update
        this.authService.updateUser(savedUser);

        // 2. Update this page
        this.currentUser = savedUser;
        this.errorMessage = '';

        // 3. Say so next to the Save button, until the next save
        this.showSuccess = true;
        this.cd.detectChanges(); // show it straight away
      },
      error: (err: HttpErrorResponse) => {
        this.errorMessage = serverMessage(err, 'Update failed; check your connection.');
        this.showSuccess = false;
        this.cd.detectChanges();
      }
    });
  }
}
