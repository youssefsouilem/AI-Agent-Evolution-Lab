// Logic behind the engine console: turns raw backend answers into something a human can read.
// The Java relay does not document its response shapes, so every reader below accepts the most
// likely field names and degrades gracefully (a missing field is simply not displayed).
import { reasonLabel } from './constants'

const pick = (source, keys) => {
  for (const key of keys) {
    if (source && source[key] !== undefined && source[key] !== null) return source[key]
  }
  return undefined
}
const toNumber = (value) => (value === undefined || value === '' || Number.isNaN(Number(value)) ? null : Number(value))
const toBool = (value) => (typeof value === 'boolean' ? value : typeof value === 'string' ? value.toLowerCase() === 'true' : undefined)

// ---------------------------------------------------------------- scenarios
// Values sent to /detect use the engine vocabulary (COMPLETED), unlike the saved checks (SUCCESS).
export const DETECT_STATUSES = [
  { value: 'COMPLETED', label: 'Terminée' },
  { value: 'FAILED', label: 'Échec' },
  { value: 'TIMEOUT', label: 'Délai dépassé' },
]
export const detectStatusLabel = (value) => DETECT_STATUSES.find((s) => s.value === value)?.label || value

export const SCENARIOS = [
  { id: 'normal', label: 'Exécution normale', hint: 'Durée, tokens et tentatives habituels.', values: { durationMs: '2400', tokensUsed: '850', retryCount: '0', status: 'COMPLETED' } },
  { id: 'slow', label: 'Exécution lente', hint: 'Teste la règle de latence (12 s).', values: { durationMs: '12000', tokensUsed: '900', retryCount: '0', status: 'COMPLETED' } },
  { id: 'unusual', label: 'Combinaison inhabituelle', hint: 'Aucune règle ne bloque, mais le profil est atypique : c’est le cas du modèle IA.', values: { durationMs: '9500', tokensUsed: '3500', retryCount: '2', status: 'COMPLETED' } },
  { id: 'retries', label: 'Trop de tentatives', hint: 'Teste la règle sur les relances.', values: { durationMs: '2500', tokensUsed: '900', retryCount: '3', status: 'COMPLETED' } },
  { id: 'failed', label: 'Exécution en échec', hint: 'Teste la règle d’échec d’exécution.', values: { durationMs: '3000', tokensUsed: '1000', retryCount: '0', status: 'FAILED' } },
  { id: 'timeout', label: 'Délai dépassé', hint: 'Une exécution interrompue par un timeout.', values: { durationMs: '60000', tokensUsed: '400', retryCount: '1', status: 'TIMEOUT' } },
]

export const blankAnalysis = { executionId: '31', ...SCENARIOS[0].values, maxAttempts: '', timeoutMs: '' }

// ---------------------------------------------------------------- validation
const isCount = (value) => value !== '' && Number.isInteger(Number(value)) && Number(value) >= 0

export function validateAnalysis(form, mode) {
  const errors = {}
  if (!isCount(form.durationMs)) errors.durationMs = 'Entrez un nombre entier positif (millisecondes).'
  if (!isCount(form.tokensUsed)) errors.tokensUsed = 'Entrez un nombre entier positif.'
  if (!isCount(form.retryCount)) errors.retryCount = 'Entrez un nombre entier positif (0 si aucune).'
  if (mode === 'detect') {
    if (form.executionId === '' || !Number.isInteger(Number(form.executionId)) || Number(form.executionId) < 1) errors.executionId = 'Entrez un identifiant supérieur à 0.'
    if (form.maxAttempts !== '' && !isCount(form.maxAttempts)) errors.maxAttempts = 'Nombre entier positif ou vide.'
    if (form.timeoutMs !== '' && !isCount(form.timeoutMs)) errors.timeoutMs = 'Nombre entier positif ou vide.'
  }
  return errors
}

export const buildScorePayload = (form) => ({
  durationMs: Number(form.durationMs),
  tokensUsed: Number(form.tokensUsed),
  retryCount: Number(form.retryCount),
})
export const buildDetectPayload = (form) => ({
  executionId: Number(form.executionId),
  ...buildScorePayload(form),
  status: form.status,
  ...(form.maxAttempts !== '' ? { maxAttempts: Number(form.maxAttempts) } : {}),
  ...(form.timeoutMs !== '' ? { timeoutMs: Number(form.timeoutMs) } : {}),
})

// Pre-fills the "new check" form of the Checks page from an engine test.
export const toCheckPrefill = (form) => ({
  executionId: form.executionId,
  durationMs: form.durationMs,
  tokensUsed: form.tokensUsed,
  retryCount: form.retryCount,
  executionStatus: form.status === 'COMPLETED' ? 'SUCCESS' : form.status,
})

// Reads a number the way a person would: 2400 ms → "2,4 s".
export const humanDuration = (value) => {
  const ms = Number(value)
  if (value === '' || Number.isNaN(ms)) return ''
  if (ms >= 60000) return `≈ ${(ms / 60000).toFixed(1).replace('.', ',')} min`
  if (ms >= 1000) return `≈ ${(ms / 1000).toFixed(1).replace('.', ',')} s`
  return `${ms} ms`
}

// ---------------------------------------------------------------- readers
export function readHealth(data) {
  if (!data || typeof data !== 'object') return { up: false, modelLoaded: undefined }
  return {
    up: String(pick(data, ['status', 'state']) ?? '').toUpperCase() === 'UP',
    modelLoaded: toBool(pick(data, ['modelLoaded', 'model_loaded', 'modelAvailable'])),
  }
}

export function readModelInfo(data) {
  if (!data || typeof data !== 'object') return null
  const features = pick(data, ['features', 'featureNames', 'feature_names'])
  return {
    name: pick(data, ['name', 'modelName', 'model_name', 'version', 'modelVersion']),
    algorithm: pick(data, ['algorithm', 'modelType', 'model_type', 'type']),
    threshold: toNumber(pick(data, ['thresholdScore', 'threshold', 'threshold_score', 'anomalyThreshold'])),
    contamination: toNumber(pick(data, ['contamination'])),
    features: Array.isArray(features) ? features.map(String) : String(features ?? '').split(',').map((f) => f.trim()).filter(Boolean),
    trainedAt: pick(data, ['trainedAt', 'trained_at', 'trainingDate']),
  }
}

// Verdict of the full detection (rules + Isolation Forest).
export function readDetection(data) {
  const severity = String(pick(data, ['severity']) ?? '').toUpperCase() || undefined
  const flag = toBool(pick(data, ['anomalyDetected', 'anomaly', 'isAnomaly', 'detected']))
  const anomalyDetected = flag ?? (severity ? severity !== 'NONE' : false)
  const source = String(pick(data, ['source', 'detectionSource']) ?? '').toUpperCase() || undefined
  const reason = String(pick(data, ['reason', 'anomalyReason']) ?? (anomalyDetected ? 'STATISTICAL_OUTLIER' : 'NONE')).toUpperCase()
  const resolvedSeverity = severity || (anomalyDetected ? (source === 'RULE' ? 'CRITICAL' : 'MINOR') : 'NONE')
  return {
    anomalyDetected,
    severity: resolvedSeverity,
    source,
    reason,
    blocking: toBool(pick(data, ['blocking', 'blocked'])) ?? false,
    score: toNumber(pick(data, ['anomalyScore', 'score', 'anomaly_score'])),
    threshold: toNumber(pick(data, ['thresholdScore', 'threshold'])),
  }
}

// Verdict of the statistical score alone. `modelThreshold` (from model/info) is used when the answer has none.
export function readScore(data, modelThreshold) {
  const score = toNumber(pick(data, ['anomalyScore', 'score', 'anomaly_score', 'rawScore']))
  const threshold = toNumber(pick(data, ['thresholdScore', 'threshold', 'threshold_score'])) ?? modelThreshold ?? null
  const flag = toBool(pick(data, ['anomalyDetected', 'anomaly', 'isAnomaly', 'outlier']))
  const over = flag ?? (score !== null && threshold !== null ? score > threshold : undefined)
  return { score, threshold, over }
}

// 'ok' | 'warn' | 'critical' | 'neutral'
export const detectionLevel = (d) => (d.severity === 'CRITICAL' ? 'critical' : d.anomalyDetected || d.severity === 'MINOR' ? 'warn' : 'ok')

export const VERDICT_TITLES = {
  ok: 'Comportement normal',
  warn: 'Anomalie à vérifier',
  critical: 'Anomalie critique',
}

// The three stages the backend goes through, with what happened at each one for this result.
export function decisionSteps(d, engineUp = true) {
  const ia = d.source === 'ISOLATION_FOREST'
  const ruleHit = d.anomalyDetected && !ia
  const rules = ruleHit
    ? { state: 'fail', label: 'Règles déterministes', detail: `Règle déclenchée : ${reasonLabel(d.reason).toLowerCase()}.` }
    : { state: 'pass', label: 'Règles déterministes', detail: 'Aucune règle déclenchée (échec, tentatives, latence, tokens).' }
  let forest
  if (ruleHit) forest = { state: 'skip', label: 'Isolation Forest (IA)', detail: 'Le résultat retenu vient d’une règle ; le score IA n’est pas déterminant.' }
  else if (d.score !== null && !d.anomalyDetected) forest = { state: 'pass', label: 'Isolation Forest (IA)', detail: 'Le score IA reste sous le seuil du modèle.' }
  else if (!ia) forest = { state: 'skip', label: 'Isolation Forest (IA)', detail: engineUp ? 'Aucun score IA dans la réponse : seules les règles ont été appliquées.' : 'Moteur Python hors ligne : seules les règles ont été appliquées.' }
  else if (d.anomalyDetected) forest = { state: 'fail', label: 'Isolation Forest (IA)', detail: 'Le score dépasse le seuil du modèle : profil statistiquement inhabituel.' }
  else forest = { state: 'pass', label: 'Isolation Forest (IA)', detail: 'Le score reste sous le seuil du modèle.' }
  const decision = {
    state: d.anomalyDetected ? 'fail' : 'pass',
    label: 'Décision',
    detail: d.anomalyDetected ? `${VERDICT_TITLES[detectionLevel(d)]}${d.blocking ? ' — le résultat ne doit pas être diffusé.' : '.'}` : 'Aucune action nécessaire.',
  }
  return [rules, forest, decision]
}

// ---------------------------------------------------------------- errors
// Turns a rejected service call ({ status, message, fields }) into a title + what to do about it.
export function describeEngineError(error) {
  const status = error?.status
  if (!status) return { title: 'Service Monitoring injoignable', help: 'Vérifiez que le backend Java est démarré (port 8086) puis réessayez.' }
  if (status === 400 || status === 422) return { title: 'Valeurs refusées par le service', help: 'Corrigez les champs signalés ci-dessous puis relancez le test.' }
  if (status === 502 || status === 503 || status === 504) return { title: 'Le moteur Python ne répond pas', help: 'Démarrez le moteur FastAPI, attendez quelques secondes, puis actualisez l’état.' }
  if (status === 404) return { title: 'Ressource introuvable', help: 'Aucun modèle ou point d’entrée correspondant : synchronisez le modèle depuis le moteur.' }
  if (status >= 500) return { title: 'Erreur interne du service', help: 'Consultez les journaux du backend Java pour connaître la cause exacte.' }
  return { title: `Requête refusée (HTTP ${status})`, help: 'Vérifiez vos droits d’accès et les valeurs saisies.' }
}
