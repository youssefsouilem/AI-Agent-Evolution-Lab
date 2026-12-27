import { authorizedFetch } from './authToken';
import { previewRequest } from './analyticsPreview';

export const localPreview = import.meta.env.VITE_M7_DATA_MODE === 'preview';

const base = (import.meta.env.VITE_M7_API_URL || '/m7-api').replace(/\/$/, '');

// Contrat d'intégration : le backend doit appliquer lui-même le périmètre utilisateur.
export async function analyticsRequest(path, { signal, body, method } = {}) {
  if (localPreview) return previewRequest(path, { signal, body, method });
  const timeout = AbortSignal.timeout(path.startsWith('/api/collection/sync') ? 120000 : path.startsWith('/api/analysis') ? 45000 : 12000);
  let response;
  try {
    response = await authorizedFetch(`${base}${path}`, {
    signal: signal ? AbortSignal.any([signal, timeout]) : timeout,
    method: method || (body ? 'POST' : 'GET'),
    headers: body ? { 'Content-Type': 'application/json' } : {},
    body: body ? JSON.stringify(body) : undefined,
    });
  } catch (error) {
    if (signal?.aborted) throw error;
    throw new Error(timeout.aborted ? 'Le service M7 met trop de temps à répondre. Réessayez.' : 'Connexion à M7 impossible. Vérifiez son démarrage et la configuration de son API.');
  }
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    throw new Error(response.status === 401 ? 'Connectez-vous pour consulter vos analyses.'
      : response.status === 403 ? 'Vous ne disposez pas des autorisations nécessaires.'
      : response.status === 404 ? 'Cette fonction n’est pas encore disponible sur l’API M7 connectée.'
      : response.status === 409 ? data?.detail || 'Cette action est en conflit avec les données actuelles. Actualisez avant de réessayer.'
      : response.status === 400 || response.status === 422 ? 'Les données envoyées ont été refusées. Vérifiez les champs et les identifiants.'
      : data?.detail || 'Le service d’analyse est momentanément indisponible. Réessayez plus tard.');
  }
  if (response.status === 204) return null;
  if (!data) throw new Error('Le service a renvoyé une réponse illisible.');
  return data;
}
