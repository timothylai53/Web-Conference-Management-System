import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { AdminDashboard } from './admin-dashboard';
import { environment } from '../../environments/environment';

describe('AdminDashboard', () => {
  let component: AdminDashboard;
  let fixture: ComponentFixture<AdminDashboard>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AdminDashboard],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(AdminDashboard);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  it('lists the pending reviewer applications', () => {
    httpMock.match(`${environment.apiUrl}/log-activities`).forEach(req => req.flush([]));
    httpMock.expectOne(`${environment.apiUrl}/reviewer-applications/pending`)
      .flush([{ application_id: 1, email: 'rev@test.com', first_name: 'Rev' }]);

    expect(component.pendingApplications.length).toBe(1);
    expect(component.pendingApplications[0].email).toBe('rev@test.com');
  });
});
