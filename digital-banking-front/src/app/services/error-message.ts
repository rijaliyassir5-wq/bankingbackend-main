import { HttpErrorResponse } from '@angular/common/http';

/** The reason given by the server, or a general message when there is none. */
export function errorMessage(err: HttpErrorResponse): string {
  if (err.status === 0) {
    return 'Impossible de joindre le serveur.';
  }
  return err.error?.detail || 'Une erreur est survenue. Réessayez plus tard.';
}
