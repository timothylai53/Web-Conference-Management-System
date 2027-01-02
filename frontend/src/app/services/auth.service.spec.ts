import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AuthService } from './auth.service';
import { environment } from '../../environments/environment';

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('tests run against the development API address', () => {
    expect(environment.apiUrl).toBe('http://localhost:8080/api');
  });

  it('logs in through the configured API address', () => {
    service.login('author@test.com', 'secret').subscribe();

    const req = httpMock.expectOne(`${environment.apiUrl}/auth/login`);
    expect(req.request.method).toBe('POST');
    req.flush({ user: { user_id: 1, first_name: 'A', last_name: 'B', email: 'author@test.com' } });
  });

  it('keeps the login token until logout', () => {
    service.login('author@test.com', 'secret').subscribe();
    httpMock.expectOne(`${environment.apiUrl}/auth/login`)
      .flush({ user: { user_id: 1, first_name: 'A', last_name: 'B', email: 'author@test.com' }, token: 'abc.def' });

    expect(service.getToken()).toBe('abc.def');

    service.logout();
    expect(service.getToken()).toBeNull();
    expect(localStorage.getItem('authToken')).toBeNull();
  });

  // A role the Admin changed only showed after logging in again
  it('refreshes the stored user, role and token from the server', () => {
    service.loginSuccess({ user_id: 1, first_name: 'A', last_name: 'B', email: 'a@test.com', role: 'Author' }, 'old.token');

    service.refreshUser().subscribe();
    const req = httpMock.expectOne(`${environment.apiUrl}/auth/me`);
    expect(req.request.method).toBe('GET');
    req.flush({ user: { user_id: 1, first_name: 'A', last_name: 'B', email: 'a@test.com', role: 'Chair' }, token: 'new.token' });

    expect(service.getCurrentUser()?.role).toBe('Chair');
    expect(service.getToken()).toBe('new.token');
    expect(JSON.parse(localStorage.getItem('currentUser') ?? '{}').role).toBe('Chair');
  });
});
