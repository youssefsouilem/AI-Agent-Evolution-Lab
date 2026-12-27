import { getAccessToken } from './authToken'
import axios from 'axios'
import { getAccessToken } from './authToken.js'

const client = axios.create({
  baseURL: import.meta.env.DEV ? '' : (import.meta.env.VITE_MONITORING_API_URL || 'http://localhost:8086'),
  headers: { 'Content-Type': 'application/json' },
  timeout: 30000,
})

client.interceptors.request.use(async (config) => {
  const token = await getAccessToken()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

// Picks the most readable sentence from an error body: Spring's default body starts with a timestamp,
// so `message` / `error` are tried first, then the first text value (validation errors are { field: text }).
const readableMessage = (data) => {
  if (typeof data === 'string') return data.trim() && data.length < 200 && !data.trim().startsWith('<') ? data.trim() : undefined
  if (!data || typeof data !== 'object') return undefined
  for (const key of ['message', 'error', 'detail', 'title']) {
    if (typeof data[key] === 'string' && data[key].trim()) return data[key]
  }
  return Object.values(data).find((value) => typeof value === 'string' && value.trim())
}
const FALLBACK = {
  400: 'Les valeurs envoyées sont invalides.',
  404: 'Élément introuvable.',
  409: 'Cette action est en conflit avec l’état actuel des données.',
  422: 'Les valeurs envoyées sont invalides.',
  500: 'Le service a rencontré une erreur interne.',
  502: 'Le moteur de détection ne répond pas.',
  503: 'Le service est temporairement indisponible.',
  504: 'Le service a mis trop de temps à répondre.',
}

client.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status
    const data = error.response?.data
    const fields = data && typeof data === 'object' ? data : {}
    let message
    if (!error.response) message = error.code === 'ECONNABORTED' ? 'Le service met trop de temps à répondre.' : 'Service indisponible : vérifiez que le backend est démarré.'
    else message = readableMessage(data) || FALLBACK[status] || error.response.statusText || 'Une erreur est survenue.'
    return Promise.reject({ status, message, fields })
  },
)

const request = (method, url, data, config) => client({ method, url, data, ...config }).then((res) => res.data)
const crud = (path) => ({
  list: () => request('get', path),
  get: (id) => request('get', `${path}/${id}`),
  create: (data) => request('post', path, data),
  update: (id, data) => request('put', `${path}/${id}`, data),
  remove: (id) => request('delete', `${path}/${id}`),
})

export const anomalyChecksApi = {
  ...crud('/api/anomaly-checks'),
  detected: () => request('get', '/api/anomaly-checks/detected'),
  byAgent: (id) => request('get', `/api/anomaly-checks/agent/${id}`),
  byExecution: (id) => request('get', `/api/anomaly-checks/execution/${id}`),
  range: (from, to) => request('get', '/api/anomaly-checks/range', undefined, { params: { from, to } }),
  summary: () => request('get', '/api/anomaly-checks/summary'),
}

export const alertsApi = {
  ...crud('/api/alerts'),
  byStatus: (status) => request('get', '/api/alerts/status', undefined, { params: { status } }),
  acknowledge: (id) => request('post', `/api/alerts/${id}/acknowledge`),
  resolve: (id) => request('post', `/api/alerts/${id}/resolve`),
}

export const modelVersionsApi = {
  ...crud('/api/model-versions'),
  active: () => request('get', '/api/model-versions/active'),
  activate: (id) => request('post', `/api/model-versions/${id}/activate`),
  deactivate: (id) => request('post', `/api/model-versions/${id}/deactivate`),
  sync: () => request('post', '/api/model-versions/sync'),
}

export const anomalyEngineApi = {
  health: () => request('get', '/api/anomaly-engine/health'),
  modelInfo: () => request('get', '/api/anomaly-engine/model/info'),
  reloadModel: () => request('post', '/api/anomaly-engine/model/reload'),
  score: (data) => request('post', '/api/anomaly-engine/score', data),
  detect: (data) => request('post', '/api/anomaly-engine/detect', data),
}
