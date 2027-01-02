import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { FileDownloadService } from './file-download.service';
import { environment } from '../../environments/environment';

describe('FileDownloadService', () => {
  let service: FileDownloadService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(FileDownloadService);
    httpMock = TestBed.inject(HttpTestingController);
    URL.createObjectURL = vi.fn(() => 'blob:file');
    URL.revokeObjectURL = vi.fn();
  });

  afterEach(() => httpMock.verify());

  // A plain <a href> cannot send the login token, so files are fetched through HttpClient
  it('fetches the file through the API and saves it under the given name', () => {
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);
    let saved = false;

    service.save('abc.pdf', 'My paper.pdf').subscribe(() => (saved = true));

    const req = httpMock.expectOne(`${environment.apiUrl}/files/abc.pdf`);
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob(['%PDF-']));

    expect(click).toHaveBeenCalled();
    expect(saved).toBe(true);
  });

  it('uploads a file and returns the stored name', () => {
    let stored = '';
    service.upload(new File(['%PDF-'], 'receipt.pdf')).subscribe(name => (stored = name));

    const req = httpMock.expectOne(`${environment.apiUrl}/files/upload`);
    expect(req.request.body instanceof FormData).toBe(true);
    req.flush({ filename: 'uuid.pdf' });

    expect(stored).toBe('uuid.pdf');
  });

  // A receipt whose payment was refused would otherwise stay in the upload folder
  it('takes back an upload through the take-back endpoint', () => {
    let done = false;
    service.takeBackUpload('uuid.pdf').subscribe(() => (done = true));

    const req = httpMock.expectOne(`${environment.apiUrl}/files/upload/uuid.pdf`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });

    expect(done).toBe(true);
  });
});
