// M5 — Appels vers le microservice d'optimisation, en passant par l'API Gateway (voir vite.config.js).
import { getAccessToken } from './authToken.js';
import { ApiError } from './optimizationError.js';

export { ApiError, friendlyError } from './optimizationError.js';

const BASE = `${import.meta.env.VITE_OPTIMIZATION_API_URL || ''}/api/optimizations`;

async function http(path, { method = 'GET', body, params, freshToken = false } = {}) {
  const query = new URLSearchParams(
    Object.entries(params || {}).filter(([, v]) => v !== undefined && v !== null && v !== ''),
  ).toString();
  const headers = { Accept: 'application/json' };
  const token = await getAccessToken(freshToken ? -1 : undefined);
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  let res;
  try {
    res = await fetch(`${BASE}${path}${query ? `?${query}` : ''}`, {
      method, headers, body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(0, 'Le serveur ne répond pas.');
  }
  if (res.status === 204) return null;
  let data = null;
  try { data = await res.json(); } catch { /* corps vide */ }
  if (!res.ok) throw new ApiError(res.status, data?.message, data?.fields);
  return data;
}

// ----- Études (CRUD)
export const listStudies = (params) => http('', { params });
export const getStudy = (id) => http(`/${id}`);
// M5 garde le jeton reçu ici pour toute la durée de l'étude : on en demande donc un neuf (valable 1 heure).
export const createStudy = (body) => http('', { method: 'POST', body, freshToken: true });
export const updateStudy = (id, body) => http(`/${id}`, { method: 'PUT', body, freshToken: true });
export const restartStudy = (id) => http(`/${id}/restart`, { method: 'POST', freshToken: true });
export const renameStudy = (id, name) => http(`/${id}`, { method: 'PATCH', body: { name } });
export const deleteStudy = (id) => http(`/${id}`, { method: 'DELETE' });
export const cancelStudy = (id) => http(`/${id}/cancel`, { method: 'POST' });
export const applyBest = (id, body) => http(`/${id}/apply`, { method: 'POST', body });

// ----- Résultats
export const getTrials = (id, params) => http(`/${id}/trials`, { params });
export const getBest = (id) => http(`/${id}/best`);
export const getImportance = (id) => http(`/${id}/importance`);

// ----- Données du formulaire, lues par M5 dans M1 (agents, versions, réglages) et M4 (benchmarks)
export const listAgents = () => http('/refs/agents');
export const listAgentVersions = (agentId) => http(`/refs/agents/${agentId}/versions`);
export const listBenchmarks = () => http('/refs/benchmarks');
export const getParameters = (agentId, versionId) => http('/parameters', { params: { agentId, versionId } });

// ----- Administrateur
export const getStats = () => http('/stats');
export const getHealth = () => http('/health');
