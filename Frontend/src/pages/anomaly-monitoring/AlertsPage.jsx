import { useCallback, useEffect, useMemo, useState } from 'react'
import { alertsApi, anomalyChecksApi } from '../../services/monitoringApi'
import { ALERT_SEVERITIES, ALERT_STATUSES, SEVERITIES, reasonLabel, statusLabel } from '../../components/anomaly-monitoring/constants'
import { AlertRow, ConfirmDialog, EmptyState, ErrorBanner, Field, Hint, ListCard, Loading, Modal, PageHeader, SearchInput, SectionHeader, SelectField, Stats, TextareaField, Toast } from '../../components/anomaly-monitoring/ui'
import '../../components/anomaly-monitoring/anomaly-monitoring.css'

const blank = { severity: 'MINOR', message: '', anomalyCheckId: '' }

export default function AlertsPage() {
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [query, setQuery] = useState('')
  const [status, setStatus] = useState('ALL')
  const [severity, setSeverity] = useState('ALL')
  const [modal, setModal] = useState(null)
  const [remove, setRemove] = useState(null)
  const [toast, setToast] = useState('')

  // The full list is loaded once and filtered client-side so the counters always stay correct.
  const load = useCallback(async () => {
    setLoading(true); setError(null)
    try { setItems(await alertsApi.list()) } catch (e) { setError(e) } finally { setLoading(false) }
  }, [])
  useEffect(() => { load() }, [load])

  const filtered = useMemo(() => items.filter((item) => (
    (!query || String(item.message).toLowerCase().includes(query.toLowerCase()) || alertMessageText(item).includes(query.toLowerCase())) &&
    (status === 'ALL' || String(item.status).toUpperCase() === status) &&
    (severity === 'ALL' || item.severity === severity)
  )), [items, query, status, severity])
  const count = (value) => items.filter((x) => String(x.status).toUpperCase() === value).length

  const save = async () => {
    try {
      const { severity: sev, message, anomalyCheckId } = modal.form
      const editing = Boolean(modal.item)
      const result = editing
        ? await alertsApi.update(modal.item.id, { severity: sev, message })
        : await alertsApi.create({ severity: sev, message, anomalyCheckId: Number(anomalyCheckId) })
      setItems((old) => editing ? old.map((x) => x.id === result.id ? result : x) : [result, ...old])
      setModal(null)
      setToast('Alerte enregistrée')
    } catch (e) { setToast(e.message) }
  }
  const action = async (id, fn, message) => {
    try { const result = await fn(id); setItems((old) => old.map((x) => x.id === result.id ? result : x)); setToast(message) } catch (e) { setToast(e.message) }
  }
  const removeItem = async () => {
    try { await alertsApi.remove(remove.id); setItems((old) => old.filter((x) => x.id !== remove.id)); setToast('Alerte supprimée') } catch (e) { setToast(e.message) }
    setRemove(null)
  }

  return (
    <div>
      <PageHeader crumb="Alertes" title="Alertes" subtitle="Sélectionnez une alerte pour l'acquitter ou la résoudre." action="Créer une alerte" onAction={() => setModal({ item: null, form: { ...blank } })} />
      <Stats items={[
        { label: 'Total des alertes', value: items.length },
        { label: 'Ouvertes', value: count('OPEN') },
        { label: 'Acquittées', value: count('ACKNOWLEDGED') },
        { label: 'Résolues', value: count('RESOLVED') },
      ]} />
      <div className="m6-filters">
        <SearchInput value={query} onChange={setQuery} placeholder="Rechercher dans les messages…" />
        <label className="m6-select"><select value={status} onChange={(e) => setStatus(e.target.value)} aria-label="Statut"><option value="ALL">Toutes les alertes</option>{ALERT_STATUSES.map((x) => <option key={x} value={x}>{statusLabel(x)}</option>)}</select></label>
        <label className="m6-select"><select value={severity} onChange={(e) => setSeverity(e.target.value)} aria-label="Sévérité"><option value="ALL">Toutes les sévérités</option>{SEVERITIES.map((x) => <option key={x} value={x}>{statusLabel(x)}</option>)}</select></label>
      </div>
      {error && <ErrorBanner error={error} retry={load} />}
      {loading ? <Loading /> : <>
        <SectionHeader title="Alertes" count={`${filtered.length} alerte(s)`} />
        <ListCard>{filtered.length ? filtered.map((item) => (
          <AlertRow key={item.id} item={item}
            onAcknowledge={() => action(item.id, alertsApi.acknowledge, 'Alerte acquittée')}
            onResolve={() => action(item.id, alertsApi.resolve, 'Alerte résolue')}
            onEdit={() => setModal({ item, form: { severity: item.severity, message: item.message, anomalyCheckId: item.anomalyCheckId ?? '' } })}
            onDelete={() => setRemove(item)} />
        )) : <EmptyState />}</ListCard>
      </>}
      {modal && (
        <Modal title={modal.item ? 'Modifier l’alerte' : 'Créer une alerte'} onClose={() => setModal(null)} onSubmit={save}>
          <AlertForm editing={Boolean(modal.item)} form={modal.form} onChange={(form) => setModal((old) => ({ ...old, form }))} />
        </Modal>
      )}
      {remove && <ConfirmDialog title="Supprimer cette alerte ?" onCancel={() => setRemove(null)} onConfirm={removeItem} />}
      <Toast message={toast} onDone={() => setToast('')} />
    </div>
  )
}

const alertMessageText = (item) => reasonLabel(String(item.message || '').replaceAll(' ', '_')).toLowerCase()

// The backend requires an existing check, and each check can carry only one alert.
function AlertForm({ form, onChange, editing }) {
  const [checks, setChecks] = useState(null)
  useEffect(() => {
    if (editing) return undefined
    let live = true
    anomalyChecksApi.list().then((all) => live && setChecks(all.filter((x) => !x.alertId))).catch(() => live && setChecks([]))
    return () => { live = false }
  }, [editing])
  const set = (name) => (e) => onChange({ ...form, [name]: e.target.value })
  return (
    <div className="m6-form-grid">
      <SelectField label="Sévérité" value={form.severity} onChange={set('severity')}>{ALERT_SEVERITIES.map((x) => <option key={x} value={x}>{statusLabel(x)}</option>)}</SelectField>
      {editing
        ? <Field label="Vérification liée" value={`#${form.anomalyCheckId}`} disabled readOnly />
        : (
          <SelectField label="Vérification liée" required value={form.anomalyCheckId} onChange={set('anomalyCheckId')} disabled={checks === null}>
            <option value="">{checks === null ? 'Chargement…' : 'Choisir une vérification'}</option>
            {(checks || []).map((c) => <option key={c.id} value={c.id}>#{c.id} · Agent {c.agentId} · Exéc. {c.executionId} · {statusLabel(c.severity)}</option>)}
          </SelectField>
        )}
      {!editing && checks && checks.length === 0 && <div className="m6-full"><Hint>Toutes les vérifications ont déjà une alerte (ou il n’y en a aucune).</Hint></div>}
      <TextareaField label="Message" className="m6-full" required value={form.message} onChange={set('message')} />
    </div>
  )
}
