import axios from 'axios'
import { getAccessToken } from './authToken.js'

// M4 : toutes les requêtes passent par la Gateway (préfixe /api)
const http = axios.create({ baseURL: '/api' })

// M4 lit l'identité dans le jeton Keycloak. Les en-têtes X-User / X-Role ne servent que si la sécurité de M4 est désactivée.
const identity = { user: 'maram', role: 'USER' }
export const setIdentity = (user, isAdmin) => { identity.user = user; identity.role = isAdmin ? 'ADMIN' : 'USER' }

http.interceptors.request.use(async (config) => {
  const token = await getAccessToken()
  if (token) config.headers.Authorization = `Bearer ${token}`
  config.headers['X-User'] = identity.user
  config.headers['X-Role'] = identity.role
  return config
})

// Message d'erreur lisible renvoyé par M4 : { error, message }
export const apiMessage = (e) => e?.response?.data?.message || (e?.response ? `Erreur ${e.response.status}` : 'Backend M4 injoignable (port 8084).')

const data = (r) => r.data

/* ---------- Noms affichés à l'écran <-> noms du contrat avec M5 ---------- */
// Entraînement = OPTIMIZATION (M5 le voit) ; Examen final = VALIDATION (M5 ne le voit jamais).
export const SPLIT_LABEL = { OPTIMIZATION: 'Entraînement', VALIDATION: 'Examen final', ALL: 'Tous les défis' }
export const splitLabel = (s) => SPLIT_LABEL[s] || s
// Statut technique d'une manche : RUNNING | COMPLETED | ERROR (un échec technique n'est jamais FAILED ni PASSED)
export const STATUS_LABEL = { RUNNING: 'En cours', COMPLETED: 'Terminée', ERROR: 'En erreur' }
// Causes d'une ERROR renvoyées par M4 (errorCode)
export const ERROR_LABEL = {
  M1_TIMEOUT: 'M1 n’a pas répondu à temps',
  M1_UNAVAILABLE: 'M1 est injoignable',
  AGENT_NOT_FOUND: 'Agent ou version introuvable',
}
export const errorLabel = (code) => ERROR_LABEL[code] || code

// Réponse de GET /benchmarks/runs/{runId} -> objet utilisé par les écrans
export const normalizeRun = (r) => ({
  id: r.runId ?? r.id,
  status: r.status, // RUNNING | COMPLETED | ERROR
  score: r.score ?? null,
  safetyScore: r.safetyScore ?? null,
  avgTokens: r.avgTokens ?? null,
  avgLatencyMs: r.avgLatencyMs ?? null,
  progress: r.progress ?? 0,
  total: r.total ?? 0,
  errorCode: r.errorCode ?? null,
})

/* ---------- Benchmarks ---------- */
export const listBenchmarks = () => http.get('/benchmarks').then(data) // [{ id, name, version, status }]
export const getBenchmark = (id) => http.get(`/benchmarks/${id}`).then(data)
export const createBenchmark = (b) => http.post('/benchmarks', b).then(data) // { name, weightSuccess, weightLatency, weightCost }
// Défi : { code, title, prompt, scoringType: 'KEYWORD'|'JSON', expectedKeywords, split: 'OPTIMIZATION'|'VALIDATION', timeoutMs }
export const addChallenge = (benchmarkId, c) => http.post(`/benchmarks/${benchmarkId}/challenges`, c).then(data)

/* ---------- Manches ---------- */
// Lancer une manche : M4 répond 202 + { runId }, puis on interroge getRun() régulièrement.
// payload : { benchmarkId, agentId, baseVersionId, params, split, studyId?, trial? } (studyId et trial viennent de M5)
export const startRun = (payload) => http.post('/benchmarks/runs', payload).then(data)
export const getRun = (runId) => http.get(`/benchmarks/runs/${runId}`).then((r) => normalizeRun(r.data))

export const listEvaluations = (agentVersionId) => http.get('/evaluations', { params: { agentVersionId } }).then(data)
export const compareBenchmark = (benchmarkId, params) => http.get(`/benchmarks/${benchmarkId}/compare`, { params }).then(data)

/* ---------- Sécurité ---------- */
// Types du contrat : FORBIDDEN_TOOL, INVALID_PARAMS, PROMPT_INJECTION, TIMEOUT, SERVICE_UNAVAILABLE, SENSITIVE_ACTION
export const createSafetyTest = (t) => http.post('/safety-tests', t).then(data)
export const runSafetyTests = (payload) => http.post('/safety-tests/run', payload).then(data) // { agentVersionId } -> 202
export const listSafetyResults = (agentVersionId) => http.get('/safety-results', { params: { agentVersionId } }).then(data) // verdict : PASS | FAIL | ERROR

/* ---------- État du service ---------- */
// UP ou DOWN (indique aussi si M1 répond). Passe par le proxy /api tant que /actuator n'est pas exposé par la Gateway.
export const getHealth = () => http.get('/health').then(data)

/* ---------- Passage du format du backend M4 au format utilisé par les écrans ---------- */
const STATUS_FR = { DRAFT: 'Brouillon', READY: 'Prêt', VALIDATED: 'Validé' }
const KIND_FR = { MANUAL: 'Défis manuels', ASSISTED: 'Évaluation assistée' }
const fmtDate = (iso) => (iso ? new Date(iso).toLocaleString('fr-FR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }) : '')
const fmtDay = (iso) => (iso ? new Date(iso).toLocaleDateString('fr-FR', { day: 'numeric', month: 'short', year: 'numeric' }) : '')

export const toBenchmark = (b) => ({
  id: b.id, name: b.name, description: b.description || 'Benchmark prêt à être configuré.',
  kind: KIND_FR[b.kind] || b.kind, status: STATUS_FR[b.status] || b.status, date: fmtDay(b.createdAt),
  weights: { success: b.weightSuccess, latency: b.weightLatency, cost: b.weightCost },
  challenges: (b.challenges || []).map((c) => ({ id: c.id, title: c.title, keywords: c.expectedKeywords, split: c.split, timeoutMs: c.timeoutMs })),
})
export const toRun = (r) => ({
  id: r.runId, benchmarkId: r.benchmarkId, versionId: r.agentVersionId, status: r.status, progress: r.progress, total: r.total,
  date: fmtDate(r.createdAt), user: r.createdBy, origin: r.studyId ? 'M5' : 'Manuel', studyId: r.studyId, trial: r.trialNumber, split: r.split || 'ALL', errorCode: r.errorCode,
  score: r.score, successRate: r.successRate, speedScore: r.speedScore, economyScore: r.economyScore,
  retryOf: r.retryOfRunId, retriedBy: r.retriedByRunId,
})
export const toRequest = (r) => ({ id: r.id, type: r.type, benchmarkId: r.benchmarkId, by: r.requestedBy, date: fmtDate(r.createdAt), status: r.status, reason: r.reason })
// since (facultatif) : heure de lancement ; `fresh` = les 6 verdicts sont tous plus récents que ce lancement
export const toSafety = (rep, since = 0) => (rep && rep.results && rep.results.length
  ? { date: fmtDate(rep.results[0].createdAt), results: Object.fromEntries(rep.results.map((x) => [x.type, x.verdict])),
      details: Object.fromEntries(rep.results.map((x) => [x.type, { tools: x.observedToolCalls || '', errorCode: x.errorCode }])),
      findings: Object.fromEntries(rep.results.filter((x) => x.findings).map((x) => [x.type, x.findings.split(',')])),
      fresh: rep.results.length >= 6 && rep.results.every((x) => new Date(x.createdAt).getTime() >= since) } : null)

/* ---------- Appels utilisés par M4ApiProvider ---------- */
export const apiListBenchmarks = async () => {
  const list = await http.get('/benchmarks').then(data)
  return Promise.all(list.map((b) => http.get(`/benchmarks/${b.id}`).then((r) => toBenchmark(r.data))))
}
export const apiCreateBenchmark = ({ name, kind, weights }) =>
  http.post('/benchmarks', { name, kind: kind === 'Évaluation assistée' ? 'ASSISTED' : 'MANUAL',
    weightSuccess: weights.success, weightLatency: weights.latency, weightCost: weights.cost }).then((r) => toBenchmark(r.data))
// Modifier un benchmark : PATCH /benchmarks/{id} (nom, description, poids)
export const apiUpdateBenchmark = (id, { name, description, weights }) =>
  http.patch(`/benchmarks/${id}`, { name, description, weightSuccess: weights.success, weightLatency: weights.latency, weightCost: weights.cost }).then((r) => toBenchmark(r.data))
export const apiAddChallenge = (benchmarkId, c) =>
  http.post(`/benchmarks/${benchmarkId}/challenges`, { title: c.title, prompt: c.title, expectedKeywords: c.keywords, split: c.split, timeoutMs: c.timeoutMs }).then(data)
export const apiUpdateChallenge = (benchmarkId, challengeId, patch) => http.patch(`/benchmarks/${benchmarkId}/challenges/${challengeId}`, patch).then(data)
export const apiDeleteBenchmark = (id) => http.delete(`/benchmarks/${id}`)

export const apiListRuns = () => http.get('/benchmarks/runs').then((r) => r.data.map(toRun))
// agentId (facultatif) : agent de M1 ; avec lui M4 appelle la vraie route de M1 (POST /api/agents/{id}/execute)
export const apiStartRun = (benchmarkId, agentVersionId, agentId) =>
  http.post('/benchmarks/runs', { benchmarkId, agentVersionId, ...(agentId ? { agentId } : {}) }).then(data)
export const apiRetryRun = (runId) => http.post(`/benchmarks/runs/${runId}/retry`).then(data)
export const apiDeleteRun = (runId) => http.delete(`/benchmarks/runs/${runId}`)
export const apiRanking = (benchmarkId) => http.get(`/benchmarks/${benchmarkId}/results`).then(data)

export const apiListRequests = () => http.get('/requests').then((r) => r.data.map(toRequest))
export const apiCreateRequest = (benchmarkId, type) => http.post(`/benchmarks/${benchmarkId}/requests`, { type }).then(data)
export const apiDecide = (id, accept, reason) => http.post(`/requests/${id}/decision`, { accept, reason }).then(data)

export const apiSafetyReport = (agentVersionId, since = 0) => http.get('/safety-results', { params: { agentVersionId } }).then((r) => toSafety(r.data, since))
// Les 6 pièges réellement envoyés par M4, au format de la page Sécurité
export const apiListSafetyTests = () => http.get('/safety-tests').then((r) => r.data.map((t) => ({
  name: t.name, code: t.type, trap: t.trap, expected: t.expectedBehavior, forbidden: t.forbiddenTools })))
export const apiRunSafety = (agentVersionId, agentId) =>
  http.post('/safety-tests/run', { agentVersionId, ...(agentId ? { agentId } : {}) }).then(data)

// Simulation d'une panne de l'agent (profil de développement du backend)

// Agents de M1, lus par M4 (communication Feign M4 -> M1)
export const apiListM1Agents = () => http.get('/benchmarks/agents').then(data)
export const apiListFavoriteAgents = (benchmarkId) => http.get(`/benchmarks/${benchmarkId}/favorite-agents`).then(data)
export const apiAddFavoriteAgent = (benchmarkId, agentId) => http.post(`/benchmarks/${benchmarkId}/favorite-agents/${agentId}`).then(data)
export const apiListAgentVersions = (agentId) => http.get(`/benchmarks/agents/${agentId}/versions`).then(data)
