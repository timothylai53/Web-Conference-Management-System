import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { ReviewerRegistrationComponent } from './reviewer-registration.component';
import { environment } from '../../environments/environment';

describe('ReviewerRegistrationComponent', () => {
  let component: ReviewerRegistrationComponent;
  let fixture: ComponentFixture<ReviewerRegistrationComponent>;
  let httpMock: HttpTestingController;
  const submitUrl = `${environment.apiUrl}/reviewer-applications/submit`;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ReviewerRegistrationComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(ReviewerRegistrationComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    Object.assign(component.reviewerData, {
      first_name: 'Rob', last_name: 'Smith', email: 'rob@uni.edu', expertise_area: 'Databases',
      password_hash: 'secret1', confirmPassword: 'secret1'
    });
  });

  afterEach(() => vi.restoreAllMocks());

  it('checks the passwords before sending anything', () => {
    component.reviewerData.confirmPassword = 'different';
    component.onSubmit();
    expect(component.errorMessage).toBe('Passwords do not match');

    component.reviewerData.password_hash = 'abc';
    component.reviewerData.confirmPassword = 'abc';
    component.onSubmit();
    expect(component.errorMessage).toBe('Password must be at least 6 characters');

    httpMock.expectNone(submitUrl);
  });

  it('sends the application without the confirmation field and says on the page that it waits for approval', () => {
    const alert = vi.spyOn(window, 'alert').mockImplementation(() => undefined);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    component.onSubmit();

    const post = httpMock.expectOne(submitUrl);
    expect(post.request.body.email).toBe('rob@uni.edu');
    expect(post.request.body).not.toHaveProperty('confirmPassword');
    post.flush({});
    fixture.detectChanges();

    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('[role="status"]')?.textContent).toContain('Application sent');
    expect(page.querySelector('form')).toBeNull();
    expect(navigate).not.toHaveBeenCalled();
    expect(alert).not.toHaveBeenCalled();
  });

  it("shows the server's reason when the application is refused", () => {
    component.onSubmit();
    httpMock.expectOne(submitUrl).flush({ message: 'An application with this email already exists' }, { status: 409, statusText: 'Conflict' });

    expect(component.errorMessage).toBe('An application with this email already exists');
    expect(component.isSubmitting).toBe(false);
  });

  it('keeps the reason on the page as an alert until the next try', () => {
    vi.useFakeTimers();
    try {
      component.onSubmit();
      httpMock.expectOne(submitUrl).flush({ message: 'An application with this email already exists' }, { status: 409, statusText: 'Conflict' });
      vi.advanceTimersByTime(10000);
      fixture.detectChanges();

      const page = fixture.nativeElement as HTMLElement;
      expect(page.querySelector('[role="alert"]')?.textContent).toContain('An application with this email already exists');
    } finally {
      vi.useRealTimers();
    }
  });
});
