import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthComponent } from './auth';
import { environment } from '../../environments/environment';

describe('AuthComponent', () => {
  let component: AuthComponent;
  let fixture: ComponentFixture<AuthComponent>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [AuthComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(AuthComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  it('keeps the login token and opens the page for the role', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    component.loginObj = { email: 'author@test.com', password: 'secret' };

    component.onLogin();
    httpMock.expectOne(`${environment.apiUrl}/auth/login`)
      .flush({ user: { user_id: 8, email: 'author@test.com', role: 'Author' }, token: 'abc.def' });

    expect(localStorage.getItem('authToken')).toBe('abc.def');
    expect(navigate).toHaveBeenCalledWith(['/paper-submission']);
  });

  it('says so when the password is wrong', () => {
    component.loginObj = { email: 'author@test.com', password: 'wrong' };

    component.onLogin();
    httpMock.expectOne(`${environment.apiUrl}/auth/login`)
      .flush({ message: 'Invalid credentials' }, { status: 401, statusText: 'Unauthorized' });

    expect(component.errorMessage).toBe('Invalid email or password');
    expect(localStorage.getItem('authToken')).toBeNull();
  });

  // Every other failure said "Server connection failed", even when the server answered with a reason
  it("shows the server's reason when login fails for something other than the password", () => {
    component.loginObj = { email: 'author@test.com', password: 'secret' };

    component.onLogin();
    httpMock.expectOne(`${environment.apiUrl}/auth/login`)
      .flush({ message: 'Something went wrong on our side. Please try again.' }, { status: 500, statusText: 'Server Error' });

    expect(component.errorMessage).toBe('Something went wrong on our side. Please try again.');
  });

  it('says login failed when the server gives no reason', () => {
    component.loginObj = { email: 'author@test.com', password: 'secret' };

    component.onLogin();
    httpMock.expectOne(`${environment.apiUrl}/auth/login`).flush(null, { status: 503, statusText: 'Unavailable' });

    expect(component.errorMessage).toBe("Couldn't log in. Please try again.");
  });

  it("says so when the server can't be reached", () => {
    component.loginObj = { email: 'author@test.com', password: 'secret' };

    component.onLogin();
    httpMock.expectOne(`${environment.apiUrl}/auth/login`).error(new ProgressEvent('error'));

    expect(component.errorMessage).toBe("Can't reach the server. Please check your connection and try again.");
  });

  it("says the server can't be reached when signing up without a connection, not that the email is taken", () => {
    component.isRegister = true;
    component.registerObj = { firstName: 'Ada', lastName: 'Lovelace', email: 'ada@uni.edu', password: 'secret1', affiliation: 'UUM', country: 'MY' };

    component.onRegister();
    httpMock.expectOne(`${environment.apiUrl}/auth/register`).error(new ProgressEvent('error'));

    expect(component.errorMessage).toBe("Can't reach the server. Please check your connection and try again.");
  });

  it('keeps a wrong password message on the page as an alert until the next try', () => {
    vi.useFakeTimers();
    try {
      component.loginObj = { email: 'author@test.com', password: 'wrong' };

      component.onLogin();
      httpMock.expectOne(`${environment.apiUrl}/auth/login`)
        .flush({ message: 'Invalid credentials' }, { status: 401, statusText: 'Unauthorized' });
      vi.advanceTimersByTime(10000);
      fixture.detectChanges();

      const page = fixture.nativeElement as HTMLElement;
      expect(page.querySelector('[role="alert"]')?.textContent).toContain('Invalid email or password');
    } finally {
      vi.useRealTimers();
    }
  });

  it('after signing up, asks on the page to sign in with the new account', () => {
    const alert = vi.spyOn(window, 'alert').mockImplementation(() => undefined);
    component.isRegister = true;
    component.registerObj = { firstName: 'Ada', lastName: 'Lovelace', email: 'ada@uni.edu', password: 'secret1', affiliation: 'UUM', country: 'MY' };

    component.onRegister();
    httpMock.expectOne(`${environment.apiUrl}/auth/register`).flush({ user_id: 20 });
    fixture.detectChanges();

    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('[role="status"]')?.textContent).toContain('Account created. Please sign in.');
    expect(component.isRegister).toBe(false);
    expect(component.loginObj.email).toBe('ada@uni.edu');
    expect(alert).not.toHaveBeenCalled();
    vi.restoreAllMocks();
  });
});
