import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { environment } from '../../environments/environment';

// Uploaded files need the login token, which a plain <a href> link cannot send,
// so they are fetched through HttpClient (authInterceptor adds the token).
@Injectable({
  providedIn: 'root'
})
export class FileDownloadService {
  private http = inject(HttpClient);

  private readonly API = `${environment.apiUrl}/files`;

  upload(file: File): Observable<string> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<{ filename: string }>(`${this.API}/upload`, formData)
      .pipe(map(response => response.filename));
  }

  // Only the caller's latest upload, and only while nothing names it
  takeBackUpload(filename: string): Observable<unknown> {
    return this.http.delete(`${this.API}/upload/${encodeURIComponent(filename)}`);
  }

  save(filename: string, saveAs: string = filename): Observable<void> {
    return this.http.get(`${this.API}/${encodeURIComponent(filename)}`, { responseType: 'blob' }).pipe(
      map(blob => {
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = saveAs;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(url);
      })
    );
  }
}
