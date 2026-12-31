import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RegistrationPaymentComponent } from './registration-payment.component';
import { environment } from '../../environments/environment';

describe('RegistrationPaymentComponent', () => {
  let component: RegistrationPaymentComponent;
  let fixture: ComponentFixture<RegistrationPaymentComponent>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    localStorage.setItem('currentUser', JSON.stringify({ user_id: 8 }));
    await TestBed.configureTestingModule({
      imports: [RegistrationPaymentComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(RegistrationPaymentComponent);
    component = fixture.componentInstance;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  it('shows the fees from the server', () => {
    httpMock.expectOne(`${environment.apiUrl}/registrations/prices`).flush({
      currency: 'MYR', student: 120, attendee: 300, author: 300, earlyBirdDiscount: 40, earlyBirdDays: 30
    });

    component.registrationType = 'attendee';
    component.earlyBird = true;
    component.calculatePrice();

    expect(component.registrationPrice).toBe(260);
  });

  it('lists the user\'s registrations with what was paid', () => {
    httpMock.expectOne(`${environment.apiUrl}/registrations/prices`).flush({
      currency: 'MYR', student: 100, attendee: 250, author: 250, earlyBirdDiscount: 30, earlyBirdDays: 30
    });
    httpMock.expectOne(`${environment.apiUrl}/conferences`).flush([{ conference_id: 1, title: 'Smart Computing 2025' }]);
    httpMock.expectOne(`${environment.apiUrl}/registrations/user/8`).flush([{
      registration_id: 4, user_id: 8, conference_id: 1, registration_type: 'attendee',
      early_bird: false, payment_status: 'paid', registered_at: '2026-12-31T06:22:01Z'
    }]);
    httpMock.expectOne(`${environment.apiUrl}/payments`).flush([{
      payment_id: 3, registration_id: 4, amount: 250, receipt_file: 'r.pdf', payment_method: 'bank_transfer', paid_at: '2026-12-31T06:22:18Z'
    }]);

    expect(component.invoices.length).toBe(1);
    expect(component.invoices[0].conference_name).toBe('Smart Computing 2025');
    expect(component.invoices[0].amount).toBe(250);
    expect(component.invoices[0].status).toBe('paid');
    expect(component.invoices[0].receipt).toBe('r.pdf');
  });

  // The form asked for dietary requirements but never sent them
  it('sends the dietary requirements with the registration', () => {
    httpMock.expectOne(`${environment.apiUrl}/registrations/prices`).flush({
      currency: 'MYR', student: 100, attendee: 250, author: 250, earlyBirdDiscount: 30, earlyBirdDays: 30
    });
    httpMock.expectOne(`${environment.apiUrl}/conferences`).flush([{ conference_id: 1, title: 'Smart Computing 2025' }]);
    httpMock.match(() => true).forEach(req => req.flush([]));

    component.selectedConferenceId = 1 as any;
    component.registrationType = 'student';
    component.dietaryRequirements = '  Vegan, no nuts ';
    component.submitRegistration();

    const req = httpMock.expectOne(r => r.method === 'POST' && r.url === `${environment.apiUrl}/registrations`);
    expect(req.request.body.dietary_requirements).toBe('Vegan, no nuts');

    // the new row shows it straight away, without reloading the list
    req.flush({ registration_id: 9, conference_id: 1, registration_type: 'student', early_bird: false,
      payment_status: 'pending', dietary_requirements: 'Vegan, no nuts' });
    expect(component.invoices[0].dietary_requirements).toBe('Vegan, no nuts');
  });

  it('shows the dietary requirements in the registration list', () => {
    httpMock.expectOne(`${environment.apiUrl}/registrations/prices`).flush({
      currency: 'MYR', student: 100, attendee: 250, author: 250, earlyBirdDiscount: 30, earlyBirdDays: 30
    });
    httpMock.expectOne(`${environment.apiUrl}/conferences`).flush([{ conference_id: 1, title: 'Smart Computing 2025' }]);
    httpMock.expectOne(`${environment.apiUrl}/registrations/user/8`).flush([{
      registration_id: 4, user_id: 8, conference_id: 1, registration_type: 'student',
      early_bird: false, payment_status: 'pending', registered_at: '2026-12-31T06:22:01Z', dietary_requirements: 'Halal'
    }]);
    httpMock.match(() => true).forEach(req => req.flush([]));
    fixture.detectChanges();

    expect(component.invoices[0].dietary_requirements).toBe('Halal');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Diet: Halal');
  });

  // Cancel deleted the registration, which fails (and makes no sense) once it is paid
  it('offers Cancel only for registrations that are not paid yet', () => {
    httpMock.expectOne(`${environment.apiUrl}/registrations/prices`).flush({
      currency: 'MYR', student: 100, attendee: 250, author: 250, earlyBirdDiscount: 30, earlyBirdDays: 30
    });
    httpMock.expectOne(`${environment.apiUrl}/conferences`).flush([{ conference_id: 1, title: 'Smart Computing 2025' }]);
    httpMock.expectOne(`${environment.apiUrl}/registrations/user/8`).flush([
      { registration_id: 4, user_id: 8, conference_id: 1, registration_type: 'attendee', early_bird: false, payment_status: 'paid', registered_at: '2026-12-31T06:22:01Z' },
      { registration_id: 5, user_id: 8, conference_id: 1, registration_type: 'student', early_bird: false, payment_status: 'pending', registered_at: '2026-12-31T07:00:00Z' }
    ]);
    httpMock.expectOne(`${environment.apiUrl}/payments`).flush([
      { payment_id: 3, registration_id: 4, amount: 250, receipt_file: 'r.pdf', payment_method: 'bank_transfer', paid_at: '2026-12-31T06:22:18Z' }
    ]);
    fixture.detectChanges();

    const rows = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('tbody tr'));
    const cancelIn = (id: number) => rows.find(r => r.textContent!.includes('#' + id))!.querySelector('.btn-cancel');
    expect(cancelIn(4)).toBeNull();
    expect(cancelIn(5)).not.toBeNull();
  });
});
