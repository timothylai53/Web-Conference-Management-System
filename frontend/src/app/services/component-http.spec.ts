import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AdminDashboard } from '../admin-dashboard/admin-dashboard';
import { RegistrationPaymentComponent } from '../registration-payment/registration-payment.component';

// A component that imports HttpClientModule gets its own HttpClient without authInterceptor,
// so its calls go out without the login token and the backend answers 401.
describe('pages use the app HttpClient', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    localStorage.setItem('authToken', 'abc.def');
    localStorage.setItem('currentUser', JSON.stringify({ user_id: 8, role: 'Admin' }));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([])
      ]
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  function expectEveryRequestToCarryTheToken(): void {
    const requests = httpMock.match(() => true);
    expect(requests.length).toBeGreaterThan(0);
    for (const req of requests) {
      expect(req.request.headers.get('Authorization')).toBe('Bearer abc.def');
    }
  }

  it('admin dashboard', () => {
    TestBed.createComponent(AdminDashboard).detectChanges();
    expectEveryRequestToCarryTheToken();
  });

  it('registration and payment', () => {
    TestBed.createComponent(RegistrationPaymentComponent).detectChanges();
    expectEveryRequestToCarryTheToken();
  });
});
