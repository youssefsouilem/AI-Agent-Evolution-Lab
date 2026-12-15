import { EXECUTION_STATUSES, statusLabel } from './constants';

// Champs du contrat AnomalyCheckRequest existant dans M6.
export default function CheckForm({ form, onChange }) {
  return <div className="m6-detail-grid">
    {[['executionId', 'Identifiant d’exécution'], ['agentId', 'Identifiant d’agent'], ['agentVersionId', 'Version d’agent (facultatif)'], ['durationMs', 'Durée (ms)'], ['tokensUsed', 'Tokens utilisés'], ['retryCount', 'Nombre de reprises'], ['modelVersionId', 'Modèle de détection (facultatif)']].map(([key, label]) => <label key={key}>{label}<input type="number" min={key.endsWith('Id') ? 1 : 0} step="1" value={form[key]} required={!['agentVersionId', 'modelVersionId'].includes(key)} onChange={e => onChange({ ...form, [key]: e.target.value })} /></label>)}
    <label>Statut d’exécution<select value={form.executionStatus} onChange={e => onChange({ ...form, executionStatus: e.target.value })}>{EXECUTION_STATUSES.map(status => <option key={status} value={status}>{statusLabel(status)}</option>)}</select></label>
  </div>;
}
