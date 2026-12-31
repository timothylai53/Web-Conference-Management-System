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
    component.loginObj = { email: 'author@test.com', password: 'secret' } as any;

    component.onLogin();
    httpMock.expectOne(`${environment.apiUrl}/auth/login`)
      .flush({ user: { user_id: 8, email: 'author@test.com', role: 'Author' }, token: 'abc.def' });

    expect(localStorage.getItem('authToken')).toBe('abc.def');
    expect(navigate).toHaveBeenCalledWith(['/paper-submission']);
  });

  it('says so when the password is wrong', () => {
    component.loginObj = { email: 'author@test.com', password: 'wrong' } as any;

    component.onLogin();
    httpMock.expectOne(`${environment.apiUrl}/auth/login`)
      .flush({ message: 'Invalid credentials' }, { status: 401, statusText: 'Unauthorized' });

    expect(component.errorMessage).toBe('Invalid email or password');
    expect(localStorage.getItem('authToken')).toBeNull();
  });
});
