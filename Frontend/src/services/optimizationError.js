// Erreur renvoyée par l'API (ou par le simulateur). Le code HTTP n'est jamais montré à l'utilisateur.
export class ApiError extends Error {
  constructor(status, message, fields = {}) {
    super(message || `HTTP ${status}`);
    this.name = 'ApiError';
    this.status = status;
    this.fields = fields;
  }
}

// Transforme une erreur technique en phrase simple pour l'utilisateur.
export function friendlyError(err) {
  if (!err) return 'Une erreur est survenue.';
  const status = err.status;
  const own = err.message && !/^HTTP \d+/.test(err.message) ? err.message : null;
  if (status === 0) return 'Le serveur ne répond pas. Vérifiez votre connexion.';
  if (status === 400) return own || 'Certaines informations sont incorrectes.';
  if (status === 401) return 'Votre session a expiré. Reconnectez-vous.';
  if (status === 403) return "Vous n'avez pas le droit d'effectuer cette action.";
  if (status === 404) return own || 'Élément introuvable.';
  if (status === 409) return own || "Cette action n'est pas possible dans l'état actuel.";
  if (status === 503) return 'Un service est temporairement indisponible. Réessayez dans un moment.';
  return 'Une erreur est survenue. Réessayez.';
}
