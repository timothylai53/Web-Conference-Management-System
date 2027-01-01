import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { CanActivateFn } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { map, catchError } from 'rxjs/operators';
import { of } from 'rxjs';
import { environment } from '../../environments/environment';

export const acceptedPaperGuard: CanActivateFn = () => {
  const http = inject(HttpClient);
  const router = inject(Router);

  // Get current user from localStorage
  const currentUser = localStorage.getItem('currentUser');

  if (!currentUser) {
    // Not logged in, redirect to auth
    router.navigate(['/auth']);
    return false;
  }

  const user = JSON.parse(currentUser);
  const userId = user.user_id;

  // Check if user has accepted papers
  return http.get<boolean>(`${environment.apiUrl}/papers/user/${userId}/has-accepted`).pipe(
    map(hasAccepted => {
      if (hasAccepted) {
        return true;
      } else {
        // The papers page shows the reason; authors are often already on it
        router.navigate(['/paper-submission'], {
          state: { message: 'Registration and payment open once one of your papers is accepted.' },
          onSameUrlNavigation: 'reload'
        });
        return false;
      }
    }),
    catchError(() => {
      router.navigate(['/paper-submission'], {
        state: { message: "Couldn't check whether one of your papers is accepted; please try again." },
        onSameUrlNavigation: 'reload'
      });
      return of(false);
    })
  );
};
