import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

const ANONYMOUS_ENDPOINTS = ['/api/public/', '/api/auth/login', '/api/auth/register'];

function needsToken(url: string): boolean {
  return url.startsWith('/api/') && !ANONYMOUS_ENDPOINTS.some((prefix) => url.startsWith(prefix));
}

/**
 * Ajoute le JWT aux appels de l'API authentifiée uniquement. Un 401 sur un appel authentifié signifie que la
 * session n'est plus valide : on déconnecte. Un 401 sur l'accès public (mauvais mot de passe de lien) n'a rien à
 * voir avec la session et ne doit pas déconnecter.
 */
export const jwtInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const token = needsToken(request.url) ? auth.token() : null;
  if (token === null) {
    return next(request);
  }
  const authorized = request.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  return next(authorized).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401) {
        auth.logout();
      }
      return throwError(() => error);
    }),
  );
};
