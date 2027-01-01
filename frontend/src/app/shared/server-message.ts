import { HttpErrorResponse } from '@angular/common/http';

/** The reason the API gave for refusing a request (`{"message": ...}`), or the fallback when it gave none. */
export function serverMessage(e: HttpErrorResponse, fallback: string): string {
  const body = e.error as { message?: string } | null;
  return body?.message || fallback;
}
