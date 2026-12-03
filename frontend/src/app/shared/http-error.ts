import { HttpErrorResponse } from '@angular/common/http';

/** Message lisible pour les erreurs qui ne relèvent pas d'un cas métier précis. */
export function genericErrorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse && error.status === 429) {
    return 'Trop de tentatives. Patientez une minute avant de réessayer.';
  }
  if (error instanceof HttpErrorResponse && error.status === 0) {
    return 'Le serveur est injoignable.';
  }
  return 'Une erreur est survenue. Réessayez.';
}

/** Pour un refus métier (400, 409), le serveur renvoie un motif en français destiné à l'utilisateur. */
export function businessErrorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse && (error.status === 400 || error.status === 409)) {
    const detail: unknown = (error.error as { detail?: unknown } | null)?.detail;
    if (typeof detail === 'string' && detail.length > 0) {
      return detail;
    }
  }
  return genericErrorMessage(error);
}
