import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, provideRouter } from '@angular/router';
import { Observable, firstValueFrom } from 'rxjs';
import { vi } from 'vitest';
import { acceptedPaperGuard } from './accepted-paper.guard';
import { environment } from '../../environments/environment';

describe('acceptedPaperGuard', () => {
  let httpMock: HttpTestingController;
  let navigate: ReturnType<typeof vi.spyOn>;
  let alert: ReturnType<typeof vi.spyOn>;
  const check = `${environment.apiUrl}/papers/user/8/has-accepted`;

  beforeEach(() => {
    localStorage.setItem('currentUser', JSON.stringify({ user_id: 8, role: 'Author' }));
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    });
    httpMock = TestBed.inject(HttpTestingController);
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    alert = vi.spyOn(window, 'alert').mockImplementation(() => undefined);
  });

  afterEach(() => {
    vi.restoreAllMocks();
    localStorage.clear();
  });

  function runGuard(): Promise<boolean> {
    const result = TestBed.runInInjectionContext(() =>
      acceptedPaperGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot)) as Observable<boolean>;
    return firstValueFrom(result);
  }

  it('lets an author with an accepted paper in', async () => {
    const allowed = runGuard();
    httpMock.expectOne(check).flush(true);

    expect(await allowed).toBe(true);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('sends the author to their papers with the reason, not a pop-up', async () => {
    const allowed = runGuard();
    httpMock.expectOne(check).flush(false);

    expect(await allowed).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/paper-submission'],
      { state: { message: 'Registration and payment open once one of your papers is accepted.' }, onSameUrlNavigation: 'reload' });
    expect(alert).not.toHaveBeenCalled();
  });

  it('says so when the check itself fails', async () => {
    const allowed = runGuard();
    httpMock.expectOne(check).flush(null, { status: 500, statusText: 'Server Error' });

    expect(await allowed).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/paper-submission'],
      { state: { message: "Couldn't check whether one of your papers is accepted; please try again." }, onSameUrlNavigation: 'reload' });
    expect(alert).not.toHaveBeenCalled();
  });
});
