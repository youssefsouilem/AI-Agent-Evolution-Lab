// Libellés, règles d'actions et petits formateurs partagés par les écrans M5.
export const STATUS = {
  PENDING: { label: 'En attente', tone: 'neutral' },
  RUNNING: { label: 'En cours', tone: 'info' },
  COMPLETED: { label: 'Terminée', tone: 'success' },
  FAILED: { label: 'Échec', tone: 'danger' },
  CANCELLED: { label: 'Arrêtée', tone: 'cancel' },
  REJECTED: { label: 'Rejeté', tone: 'danger' },
};
export const STATUS_FILTERS = ['RUNNING', 'PENDING', 'COMPLETED', 'FAILED', 'CANCELLED'];

export const OBJECTIVES = [
  { value: 'QUALITY', label: 'Meilleure qualité' },
  { value: 'QUALITY_COST', label: 'Qualité au meilleur coût' },
  { value: 'QUALITY_SPEED', label: 'Qualité et rapidité' },
];
export const PARAM_LABELS = {
  model: 'Modèle', temperature: 'Créativité (temperature)', topP: 'Diversité (topP)', maxTokens: 'Longueur max. de réponse',
  maxTurns: "Appels d'outils maximum", style: 'Style de réponse', timeoutSeconds: 'Délai maximum (secondes)',
};
export const paramLabel = (k) => PARAM_LABELS[k] || k;

export const STOP_REASONS = {
  AUTO_CONVERGED: "L'optimisation s'est arrêtée toute seule : plus de progrès sérieux à espérer.",
  PATIENCE: "L'optimisation s'est arrêtée : aucun progrès depuis plusieurs essais.",
  MAX_TRIALS: "Le nombre d'essais prévu a été atteint.",
  BUDGET_TIME: 'La durée maximale a été atteinte.',
  BUDGET_TOKENS: 'Le budget de tokens a été atteint.',
  CANCELLED: "Vous avez arrêté l'optimisation. Les meilleurs résultats ont été conservés.",
};
export const FAILURE_REASONS = {
  M4_UNAVAILABLE: "Le service de test ne répond plus. Réessayez dans quelques minutes.",
  ENGINE_UNAVAILABLE: "Le moteur d'optimisation ne répond plus. Réessayez dans quelques minutes.",
  M5_RESTART: "Le service d'optimisation a redémarré pendant l'étude. Vous pouvez la relancer.",
  DEFAULT: "L'optimisation a rencontré un problème.",
};
export const failureText = (r) => FAILURE_REASONS[r] || FAILURE_REASONS.DEFAULT;

// ---- Formatage
export const fmtScore = (v) => (v == null ? '—' : Number(v).toFixed(1).replace(/\.0$/, ''));
export const fmtGain = (v) => (v == null ? '—' : `${v >= 0 ? '+' : ''}${Number(v).toFixed(1).replace(/\.0$/, '')} pts`);
export function fmtParam(v) {
  if (v == null) return '—';
  if (typeof v === 'number') return Number.isInteger(v) ? String(v) : String(Math.round(v * 100) / 100);
  return String(v);
}
export function fmtDate(ts) {
  if (!ts) return '—';
  return new Date(ts).toLocaleString('fr-FR', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' });
}
export function fmtDuration(ms) {
  if (!ms || ms < 0) return '—';
  const m = Math.round(ms / 60000);
  if (m < 1) return "moins d'une minute";
  if (m < 60) return `${m} min`;
  return `${Math.floor(m / 60)} h ${String(m % 60).padStart(2, '0')}`;
}
export const progressOf = (s) => (s.maxTrials ? Math.min(100, Math.round((s.completedTrials / s.maxTrials) * 100)) : 0);
export const gainOf = (s) => (s.bestScore != null && s.baselineScore != null ? s.bestScore - s.baselineScore : null);

// ---- Règles d'actions (cohérentes avec le contrat)
const RULES = {
  edit: ['PENDING'],
  rename: ['PENDING', 'RUNNING', 'COMPLETED', 'FAILED', 'CANCELLED'],
  cancel: ['PENDING', 'RUNNING'],
  restart: ['FAILED'],
  delete: ['COMPLETED', 'FAILED', 'CANCELLED'],
};
export const canDo = (action, status) => (RULES[action] || []).includes(status);

// Message simple affiché quand l'action n'est pas possible (pas de code technique).
export function blockedMessage(action, status) {
  const running = status === 'RUNNING' || status === 'PENDING';
  switch (action) {
    case 'delete': return running ? "Suppression impossible. Cette étude est en cours : arrêtez-la d'abord." : 'Suppression impossible.';
    case 'edit': return 'Modification impossible. Cette étude a déjà démarré : vous pouvez seulement changer son nom.';
    case 'cancel': return "Cette étude n'est pas en cours.";
    case 'restart': return 'Seule une étude en échec peut être relancée.';
    default: return 'Action impossible pour le moment.';
  }
}

// ---- Suivi des études pour les notifications
const WATCH_KEY = 'm5_watch';
export function getWatched() { try { return JSON.parse(localStorage.getItem(WATCH_KEY)) || []; } catch { return []; } }
export function isWatched(id) { return getWatched().includes(Number(id)); }
export function setWatched(id, on) {
  const s = new Set(getWatched());
  if (on) s.add(Number(id)); else s.delete(Number(id));
  localStorage.setItem(WATCH_KEY, JSON.stringify([...s]));
}
