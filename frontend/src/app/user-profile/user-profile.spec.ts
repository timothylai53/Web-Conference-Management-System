import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { UserProfileComponent } from './user-profile';
import { AuthService } from '../services/auth.service';

describe('UserProfileComponent', () => {
  let component: UserProfileComponent;
  let fixture: ComponentFixture<UserProfileComponent>;
  let httpMock: HttpTestingController;

  // What the login endpoint returns: role included, password never included
  const loggedInUser = {
    user_id: 7,
    email: 'reviewer@test.com',
    first_name: 'Old',
    last_name: 'Name',
    affiliation: 'UUM',
    country: 'Malaysia',
    orcid: '',
    category: 'academic',
    role: 'Reviewer'
  };

  beforeEach(async () => {
    localStorage.setItem('currentUser', JSON.stringify(loggedInUser));

    await TestBed.configureTestingModule({
      imports: [UserProfileComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])]
    }).compileComponents();

    fixture = TestBed.createComponent(UserProfileComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  function saveFirstName(name: string) {
    component.profileForm.patchValue({ first_name: name });
    component.onUpdate();
    return httpMock.expectOne(req => req.method === 'PUT' && req.url.endsWith('/api/users/7'));
  }

  it('sends only the profile fields, never a password', () => {
    const req = saveFirstName('New');

    expect(req.request.body.first_name).toBe('New');
    expect('password_hash' in req.request.body).toBe(false);
    req.flush({ ...loggedInUser, first_name: 'New', role: undefined });
  });

  // The users endpoint returns the User entity, which has no role field
  it('keeps the role after saving so role-based pages still work', () => {
    const { role, ...serverUser } = loggedInUser;
    saveFirstName('New').flush({ ...serverUser, first_name: 'New' });

    const stored = JSON.parse(localStorage.getItem('currentUser')!);
    expect(stored.first_name).toBe('New');
    expect(stored.role).toBe('Reviewer');
    expect(TestBed.inject(AuthService).getCurrentUser()?.role).toBe('Reviewer');
  });

  it('says on the page that the profile was saved, and keeps saying it', () => {
    vi.useFakeTimers();
    try {
      saveFirstName('New').flush({ ...loggedInUser, first_name: 'New' });
      vi.advanceTimersByTime(10000);
      fixture.detectChanges();

      expect((fixture.nativeElement as HTMLElement).querySelector('[role="status"]')?.textContent)
        .toContain('Your scholar profile is now up to date.');
    } finally {
      vi.useRealTimers();
    }
  });

  it('drops the saved message once the profile is edited again', () => {
    saveFirstName('New').flush({ ...loggedInUser, first_name: 'New' });
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('[role="status"]')).not.toBeNull();

    component.profileForm.patchValue({ country: 'Japan' });
    fixture.detectChanges();

    expect(page.querySelector('[role="status"]')).toBeNull();
  });

  it("shows the server's reason on the page when saving fails", () => {
    const alert = vi.spyOn(window, 'alert').mockImplementation(() => undefined);
    saveFirstName('New').flush({ message: 'Only the owner can change this profile' }, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent)
      .toContain('Only the owner can change this profile');
    expect(alert).not.toHaveBeenCalled();
    vi.restoreAllMocks();
  });
});
