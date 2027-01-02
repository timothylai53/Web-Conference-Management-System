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

    component.selectedConferenceId = 1;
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

  // The hint read conference.date, which the API doesn't send, so it was always blank
  it('shows when the chosen conference starts', () => {
    httpMock.expectOne(`${environment.apiUrl}/conferences`).flush([
      { conference_id: 1, title: 'Smart Computing', start_date: '2027-03-10' }
    ]);
    httpMock.match(() => true).forEach(req => req.flush([]));

    component.selectedConferenceId = '1';
    fixture.detectChanges();

    expect(component.getSelectedConferenceDate()).toBe('Starts Mar 10, 2027');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Starts Mar 10, 2027');
  });

  // The server turns these away, so offering them only led to an error after filling in the form
  it('offers only conferences the user can still register for', () => {
    const day = (offset: number) => {
      const d = new Date();
      d.setDate(d.getDate() + offset);
      return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    };
    httpMock.expectOne(`${environment.apiUrl}/conferences`).flush([
      { conference_id: 1, title: 'Open' },
      { conference_id: 2, title: 'Finished', status: 'completed' },
      { conference_id: 3, title: 'Deadline passed', registration_deadline: day(-1) },
      { conference_id: 4, title: 'Last day', registration_deadline: day(0) },
      { conference_id: 5, title: 'Already registered' },
      { conference_id: 6, title: 'Cancelled before' }
    ]);
    httpMock.expectOne(`${environment.apiUrl}/registrations/user/8`).flush([
      { registration_id: 7, user_id: 8, conference_id: 5, registration_type: 'student', early_bird: false, payment_status: 'pending', registered_at: '2026-12-31T06:22:01Z' },
      { registration_id: 8, user_id: 8, conference_id: 6, registration_type: 'student', early_bird: false, payment_status: 'cancelled', registered_at: '2026-12-31T06:22:01Z' }
    ]);
    httpMock.match(() => true).forEach(req => req.flush([]));
    fixture.detectChanges();

    const offered = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('#reg-conference option'))
      .map(o => o.textContent!.trim());
    expect(offered).toEqual(['Choose a conference...', 'Open', 'Last day', 'Cancelled before']);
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

  // The receipt goes up before the payment, so a refused payment left it in the upload folder
  describe('paying with a receipt', () => {
    const api = environment.apiUrl;
    const isTakeBack = (r: { method: string; url: string }) => r.method === 'DELETE';

    // The page logs each failure; keep the test output readable
    beforeEach(() => vi.spyOn(console, 'error').mockImplementation(() => undefined));
    afterEach(() => vi.restoreAllMocks());

    function payForPendingRegistration() {
      httpMock.expectOne(`${api}/conferences`).flush([{ conference_id: 1, title: 'Smart Computing 2025' }]);
      httpMock.expectOne(`${api}/registrations/user/8`).flush([{
        registration_id: 4, user_id: 8, conference_id: 1, registration_type: 'student',
        early_bird: false, payment_status: 'pending', registered_at: '2026-12-31T06:22:01Z'
      }]);
      httpMock.match(() => true).forEach(req => req.flush([]));

      component.payNow(component.invoices[0]);
      component.receiptFile = new File(['%PDF-'], 'receipt.pdf');
      component.submitPayment();
    }

    const shownError = () => {
      fixture.detectChanges();
      return (fixture.nativeElement as HTMLElement).querySelector('.form-error')?.textContent?.trim();
    };

    it('takes back the receipt when the payment is refused', () => {
      payForPendingRegistration();
      httpMock.expectOne(`${api}/files/upload`).flush({ filename: 'receipt-uuid.pdf' });
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/payments`)
        .flush({ message: 'This registration is already paid' }, { status: 409, statusText: 'Conflict' });

      httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/files/upload/receipt-uuid.pdf`)
        .flush(null, { status: 204, statusText: 'No Content' });
      expect(shownError()).toBe('Payment failed: This registration is already paid');
      expect(component.isProcessing).toBe(false);
    });

    it("takes back the receipt when the payment doesn't reach the server", () => {
      payForPendingRegistration();
      httpMock.expectOne(`${api}/files/upload`).flush({ filename: 'receipt-uuid.pdf' });
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/payments`).error(new ProgressEvent('error'));

      httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/files/upload/receipt-uuid.pdf`)
        .flush(null, { status: 204, statusText: 'No Content' });
      expect(shownError()).toContain('Payment failed');
    });

    it('keeps the receipt once the payment is saved', () => {
      payForPendingRegistration();
      httpMock.expectOne(`${api}/files/upload`).flush({ filename: 'receipt-uuid.pdf' });
      const req = httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/payments`);
      expect(req.request.body.receipt_file).toBe('receipt-uuid.pdf');
      req.flush({ payment_id: 3, registration_id: 4, amount: 100, receipt_file: 'receipt-uuid.pdf',
        payment_method: 'bank_transfer', paid_at: '2027-01-02T06:00:00Z' });

      httpMock.expectNone(isTakeBack);
      expect(component.currentStep).toBe(3);
    });

    it('takes nothing back when the receipt itself is refused', () => {
      payForPendingRegistration();
      httpMock.expectOne(`${api}/files/upload`)
        .flush({ error: 'Only PDF, JPG and PNG files are allowed' }, { status: 400, statusText: 'Bad Request' });

      httpMock.expectNone(isTakeBack);
      httpMock.expectNone(r => r.method === 'POST' && r.url === `${api}/payments`);
      expect(shownError()).toBe('Only PDF, JPG and PNG files are allowed');
    });

    it('still shows why the payment failed when the take-back fails', () => {
      payForPendingRegistration();
      httpMock.expectOne(`${api}/files/upload`).flush({ filename: 'receipt-uuid.pdf' });
      httpMock.expectOne(r => r.method === 'POST' && r.url === `${api}/payments`)
        .flush({ message: 'Registration not found' }, { status: 404, statusText: 'Not Found' });

      httpMock.expectOne(r => r.method === 'DELETE' && r.url === `${api}/files/upload/receipt-uuid.pdf`)
        .flush({ error: 'Only your latest upload can be taken back' }, { status: 403, statusText: 'Forbidden' });
      expect(shownError()).toBe('Payment failed: Registration not found');
    });
  });
});
