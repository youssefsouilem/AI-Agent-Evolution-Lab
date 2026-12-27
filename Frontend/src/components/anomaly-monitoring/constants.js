export const SEVERITIES = ['LOW', 'INFO', 'MEDIUM', 'WARNING', 'HIGH', 'CRITICAL']
export const ALERT_SEVERITIES = ['MINOR', 'CRITICAL']
export const ALERT_STATUSES = ['OPEN', 'NEW', 'ACKNOWLEDGED', 'RESOLVED']
export const EXECUTION_STATUSES = ['SUCCESS', 'FAILED', 'RUNNING', 'TIMEOUT']
export const SOURCES = ['RULE', 'ISOLATION_FOREST']

export const badgeClass = (value) => {
  const normalized = String(value || '').toUpperCase()
  if (['LOW', 'INFO'].includes(normalized)) return 'm6-badge m6-badge-blue'
  if (['MEDIUM', 'WARNING'].includes(normalized)) return 'm6-badge m6-badge-amber'
  if (normalized === 'HIGH') return 'm6-badge m6-badge-orange'
  if (normalized === 'CRITICAL') return 'm6-badge m6-badge-red'
  if (['OPEN', 'NEW'].includes(normalized)) return 'm6-badge m6-badge-red'
  if (normalized === 'ACKNOWLEDGED') return 'm6-badge m6-badge-amber'
  if (normalized === 'RESOLVED') return 'm6-badge m6-badge-green'
  return 'm6-badge'
}

export const label = (value) => String(value || '').replaceAll('_', ' ').toLowerCase().replace(/^\w/, (c) => c.toUpperCase())

const STATUS_LABELS = {
  ACKNOWLEDGED: 'Acquittée',
  CRITICAL: 'Critique',
  FAILED: 'Échec',
  HIGH: 'Élevée',
  INFO: 'Information',
  LOW: 'Faible',
  MEDIUM: 'Moyenne',
  MINOR: 'Mineure',
  NEW: 'Nouvelle',
  NONE: 'Aucune',
  OPEN: 'Ouverte',
  RESOLVED: 'Résolue',
  RUNNING: 'En cours',
  SUCCESS: 'Succès',
  TIMEOUT: 'Délai dépassé',
  WARNING: 'Avertissement',
}
export const statusLabel = (value) => STATUS_LABELS[String(value || '').toUpperCase()] || label(value)

const REASON_LABELS = {
  EXECUTION_FAILURE: 'Échec de l’exécution',
  EXCESSIVE_RETRIES: 'Trop de tentatives',
  HIGH_LATENCY: 'Durée d’exécution élevée',
  HIGH_TOKEN_USAGE: 'Utilisation élevée de tokens',
  NONE: 'Aucune anomalie',
  STATISTICAL_OUTLIER: 'Profil statistiquement inhabituel',
}
export const reasonLabel = (value) => REASON_LABELS[String(value || '').toUpperCase()] || label(value)

const SOURCE_LABELS = {
  ISOLATION_FOREST: 'Isolation Forest (IA)',
  RULE: 'Règle déterministe',
}
export const sourceLabel = (value) => SOURCE_LABELS[String(value || '').toUpperCase()] || label(value)

export const alertMessage = (value) => {
  const message = String(value || '').trim()
  if (!message) return 'Alerte détectée'
  return REASON_LABELS[message.toUpperCase()] || message
}

export function explain(detection) {
  if (!detection?.anomalyDetected) return 'Aucune anomalie n’a été détectée pour cette exécution.'
  const explanation = {
    EXECUTION_FAILURE: 'L’exécution a échoué et doit être vérifiée.',
    EXCESSIVE_RETRIES: 'Le nombre de tentatives dépasse le seuil autorisé.',
    HIGH_LATENCY: 'La durée d’exécution est supérieure au seuil attendu.',
    HIGH_TOKEN_USAGE: 'La consommation de tokens est supérieure au seuil attendu.',
    STATISTICAL_OUTLIER: 'Le profil de cette exécution s’écarte des comportements appris par le modèle.',
  }[String(detection.reason || '').toUpperCase()] || `${reasonLabel(detection.reason)} a été détectée.`
  return detection.blocking ? `${explanation} Le résultat est bloquant.` : explanation
}

export function formatDuration(value) {
  const milliseconds = Number(value)
  if (!Number.isFinite(milliseconds) || milliseconds < 0) return '—'
  if (milliseconds >= 60000) return `${(milliseconds / 60000).toFixed(1).replace('.', ',')} min`
  if (milliseconds >= 1000) return `${(milliseconds / 1000).toFixed(1).replace('.', ',')} s`
  return `${milliseconds} ms`
}

export const formatDate = (value) => value ? new Date(value).toLocaleString('fr-FR', { dateStyle: 'medium', timeStyle: 'short' }) : '—'
export const shortDate = (value) => value ? new Date(value).toLocaleDateString('fr-FR', { day: 'numeric', month: 'short', year: 'numeric' }) : '—'
