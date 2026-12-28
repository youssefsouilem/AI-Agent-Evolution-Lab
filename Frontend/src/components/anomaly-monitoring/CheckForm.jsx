import { Link } from 'react-router-dom'
import { EXECUTION_STATUSES, statusLabel } from './constants'
import { humanDuration } from './engineUtils'
import { PRESETS } from './checkFormUtils'
import { Field, SelectField } from './ui'

export default function CheckForm({ form, onChange, editing }) {
  const set = (name) => (e) => onChange({ ...form, [name]: e.target.value })
  return (
    <>
      {!editing && (
        <div className="m6-presets">
          <span>Scénarios de test</span>
          {PRESETS.map((preset) => (
            <button type="button" key={preset.label} className="m6-chip-button" onClick={() => onChange({ ...form, ...preset.values })}>{preset.label}</button>
          ))}
        </div>
      )}
      <div className="m6-form-grid">
        <Field label="Execution ID" type="number" min="1" required value={form.executionId} onChange={set('executionId')} hint="Identifiant de l’exécution à analyser." />
        <Field label="Agent ID" type="number" min="1" required value={form.agentId} onChange={set('agentId')} hint="L’agent qui a lancé cette exécution." />
        <Field label="Agent version ID (optionnel)" type="number" min="1" value={form.agentVersionId} onChange={set('agentVersionId')} hint="Laissez vide si la version n’importe pas." />
        <Field label="Durée (ms)" type="number" min="0" step="1" required value={form.durationMs} onChange={set('durationMs')} hint={humanDuration(form.durationMs) || 'Temps total mis par l’agent.'} />
        <Field label="Tokens utilisés" type="number" min="0" step="1" required value={form.tokensUsed} onChange={set('tokensUsed')} hint="Volume de texte traité par le modèle de langage." />
        <Field label="Tentatives (retries)" type="number" min="0" step="1" required value={form.retryCount} onChange={set('retryCount')} hint="Relances automatiques (0 = réussi du premier coup)." />
        <SelectField label="Statut d'exécution" value={form.executionStatus} onChange={set('executionStatus')} hint="Tout statut autre que « Succès » est traité comme un échec.">
          {EXECUTION_STATUSES.map((value) => <option key={value} value={value}>{statusLabel(value)}</option>)}
        </SelectField>
        <Field label="Modèle utilisé (optionnel)" type="number" min="1" value={form.modelVersionId} onChange={set('modelVersionId')} disabled={editing} hint={editing ? 'Fixé à la création.' : 'Laissez vide pour utiliser le modèle actif.'} />
      </div>
      {!editing && <p className="m6-hint">Vous voulez seulement essayer des valeurs ? <Link to="/monitoring/engine" style={{ color: 'var(--purple)', fontWeight: 600 }}>Testez-les dans la console du moteur</Link> : rien n’y est enregistré.</p>}
      {editing && <p className="m6-hint">Modifier les métriques ne relance pas l’analyse. Utilisez « Réanalyser » sur la page de détail pour obtenir un nouveau diagnostic.</p>}
    </>
  )
}
