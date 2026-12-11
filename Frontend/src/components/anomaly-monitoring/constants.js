// Values below mirror the M6 backend enums (Severity, AlertStatus, DetectionSource, AnomalyReason).
export const SEVERITIES = ['NONE', 'MINOR', 'CRITICAL']
export const ALERT_SEVERITIES = ['MINOR', 'CRITICAL']
export const ALERT_STATUSES = ['OPEN', 'ACKNOWLEDGED', 'RESOLVED']
// The backend treats every status other than SUCCESS as an execution failure.
export const EXECUTION_STATUSES = ['SUCCESS', 'FAILED', 'TIMEOUT']
export const SOURCES = ['RULE', 'ISOLATION_FOREST']

const LABELS = {
  NONE: 'Normal',
  MINOR: 'À vérifier',
  CRITICAL: 'Critique',
  OPEN: 'Ouverte',
  ACKNOWLEDGED: 'Acquittée',
  RESOLVED: 'Résolue',
  SUCCESS: 'Succès',
  FAILED: 'Échec',
  TIMEOUT: 'Délai dépassé',
}

export const REASON_LABELS = {
  NONE: 'Aucune anomalie détectée',
  EXECUTION_FAILURE: "Échec de l'exécution",
  EXCESSIVE_RETRIES: 'Trop de tentatives',
  HIGH_LATENCY: 'Latence trop élevée',
  HIGH_TOKEN_USAGE: 'Consommation de tokens trop élevée',
  STATISTICAL_OUTLIER: 'Comportement statistiquement inhabituel',
}

export const SOURCE_LABELS = {
  RULE: 'Règle déterministe',
  ISOLATION_FOREST: 'Isolation Forest (IA)',
}

export const badgeClass = (value) => {
  const normalized = String(value || '').toUpperCase()
  if (['NONE', 'SUCCESS', 'RESOLVED'].includes(normalized)) return 'm6-badge m6-badge-green'
  if (['MINOR', 'ACKNOWLEDGED', 'TIMEOUT'].includes(normalized)) return 'm6-badge m6-badge-amber'
  if (['CRITICAL', 'OPEN', 'FAILED'].includes(normalized)) return 'm6-badge m6-badge-red'
  return 'm6-badge'
}

export const label = (value) => String(value || '').replaceAll('_', ' ').toLowerCase().replace(/^\w/, (c) => c.toUpperCase())
export const statusLabel = (value) => LABELS[String(value || '').toUpperCase()] || label(value)
export const reasonLabel = (value) => REASON_LABELS[String(value || 'NONE').toUpperCase()] || label(value)
export const sourceLabel = (value) => SOURCE_LABELS[value] || '—'
// The backend stores the alert message as the reason name with spaces ("EXECUTION FAILURE").
export const alertMessage = (message) => REASON_LABELS[String(message || '').trim().replaceAll(' ', '_').toUpperCase()] || message

export const formatDate = (value) => value ? new Date(value).toLocaleString('fr-FR', { dateStyle: 'medium', timeStyle: 'short' }) : '—'
export const shortDate = (value) => value ? new Date(value).toLocaleDateString('fr-FR', { day: 'numeric', month: 'short', year: 'numeric' }) : '—'
export const formatDuration = (ms) => {
  const value = Number(ms) || 0
  return value >= 1000 ? `${(value / 1000).toFixed(1)} s` : `${value} ms`
}

// Plain-language explanation of why a check ended with this result.
export const explain = (item) => {
  const ia = item.source === 'ISOLATION_FOREST'
  if (!item.anomalyDetected) {
    return ia
      ? 'Aucune règle ne s’est déclenchée et le score du modèle reste sous son seuil : comportement normal.'
      : 'Aucune règle ne s’est déclenchée. Le moteur IA n’était pas disponible : seules les règles déterministes ont été appliquées.'
  }
  return ia
    ? 'Les règles n’ont rien signalé, mais le score Isolation Forest dépasse le seuil du modèle. Une anomalie statistique ne prouve pas que la réponse est fausse : elle demande une vérification.'
    : `Règle déterministe déclenchée : ${reasonLabel(item.reason).toLowerCase()}.${item.blocking ? ' Le résultat ne doit pas être diffusé.' : ''}`
}
