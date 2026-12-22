import { HttpErrorResponse } from '@angular/common/http';

/** Turns an HTTP error into a sentence that can be shown to the user. */
export function describeHttpError(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) {
    return 'Erreur inattendue.';
  }
  const body: unknown = error.error;
  if (body && typeof body === 'object' && 'message' in body) {
    const message = (body as { message?: unknown }).message;
    if (typeof message === 'string' && message.trim() !== '') {
      return message;
    }
  }
  switch (error.status) {
    case 0:
      return 'Service injoignable : vérifiez que la gateway et les microservices sont démarrés.';
    case 400:
      return 'Requête invalide.';
    case 401:
      return 'Session expirée : reconnectez-vous.';
    case 403:
      return 'Accès refusé : votre rôle ne permet pas cette action.';
    case 404:
      return 'Ressource introuvable.';
    case 409:
      return 'Conflit : cette demande a déjà été traitée.';
    case 503:
      return 'Service momentanément indisponible.';
    default:
      return `Erreur ${error.status}.`;
  }
}
