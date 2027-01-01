import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';
import { environment } from '../../environments/environment';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let router: { navigate: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    localStorage.clear();
    router = { navigate: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: Router, useValue: router }
      ]
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('sends the saved token to the API', () => {
    localStorage.setItem('authToken', 'abc.def');

    http.get(`${environment.apiUrl}/papers`).subscribe();

    const req = httpMock.expectOne(`${environment.apiUrl}/papers`);
    expect(req.request.headers.get('Authorization')).toBe('Bearer abc.def');
    req.flush([]);
  });

  it('does not send the token to other sites', () => {
    localStorage.setItem('authToken', 'abc.def');

    http.get('https://example.com/data').subscribe();

    const req = httpMock.expectOne('https://example.com/data');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('logs out and goes to the login page when the token is rejected', () => {
    localStorage.setItem('authToken', 'expired');
    localStorage.setItem('currentUser', JSON.stringify({ user_id: 1 }));

    http.get(`${environment.apiUrl}/papers`).subscribe({ error: () => undefined });
    httpMock.expectOne(`${environment.apiUrl}/papers`).flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(localStorage.getItem('authToken')).toBeNull();
    expect(TestBed.inject(AuthService).isLoggedIn()).toBe(false);
    expect(router.navigate).toHaveBeenCalledWith(['/auth']);
  });

  it('leaves a failed login alone', () => {
    http.post(`${environment.apiUrl}/auth/login`, {}).subscribe({ error: () => undefined });
    httpMock.expectOne(`${environment.apiUrl}/auth/login`).flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(router.navigate).not.toHaveBeenCalled();
  });
});
