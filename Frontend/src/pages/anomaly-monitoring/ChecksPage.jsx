import { useCallback, useEffect, useMemo, useState } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import { anomalyChecksApi } from '../../services/monitoringApi'
import { useEngineStatus } from '../../hooks/useEngineStatus'
import { SEVERITIES, SOURCES, sourceLabel, statusLabel } from '../../components/anomaly-monitoring/constants'
import { blankCheck, toCheckForm, toCheckPayload } from '../../components/anomaly-monitoring/checkFormUtils'
import CheckForm from '../../components/anomaly-monitoring/CheckForm'
import { CheckCard, ConfirmDialog, CreateCard, EmptyState, EngineChip, ErrorBanner, Loading, Modal, PageHeader, SearchInput, Stats, Toast } from '../../components/anomaly-monitoring/ui'
import '../../components/anomaly-monitoring/anomaly-monitoring.css'

export default function ChecksPage() {
  const [params, setParams] = useSearchParams()
  const location = useLocation()
  const engine = useEngineStatus()
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [query, setQuery] = useState('')
  const [only, setOnly] = useState(false)
  const [severity, setSeverity] = useState('ALL')
  const [source, setSource] = useState('ALL')
  const [modal, setModal] = useState(null)
  const [remove, setRemove] = useState(null)
  const [toast, setToast] = useState('')

  const load = useCallback(async () => {
    setLoading(true)
    try { setItems(only ? await anomalyChecksApi.detected() : await anomalyChecksApi.list()); setError(null) } catch (e) { setError(e) } finally { setLoading(false) }
  }, [only])
  useEffect(() => { load() }, [load])

  const openCreate = useCallback((prefill) => setModal({ item: null, form: { ...blankCheck, ...prefill } }), [])
  // "Nouvelle vérification" on the dashboard navigates here with ?new=1; the engine console
  // also passes the values it just tested (location.state.prefill) so the form opens pre-filled.
  useEffect(() => {
    if (params.get('new')) { openCreate(location.state?.prefill); setParams({}, { replace: true, state: null }) }
  }, [params, setParams, openCreate, location.state])

  const filtered = useMemo(() => items.filter((x) => (
    (!query || `${x.executionId} ${x.agentId}`.includes(query)) &&
    (severity === 'ALL' || x.severity === severity) &&
    (source === 'ALL' || x.source === source)
  )), [items, query, severity, source])

  const iaChecks = items.filter((x) => x.source === 'ISOLATION_FOREST')
  const iaAverage = iaChecks.length ? iaChecks.reduce((sum, x) => sum + Number(x.anomalyScore || 0), 0) / iaChecks.length : null

  const save = async () => {
    try {
      const payload = toCheckPayload(modal.form)
      const editing = Boolean(modal.item)
      const result = editing ? await anomalyChecksApi.update(modal.item.id, payload) : await anomalyChecksApi.create(payload)
      setItems((old) => editing ? old.map((x) => x.id === result.id ? result : x) : (only && !result.anomalyDetected ? old : [result, ...old]))
      setModal(null)
      setToast(editing ? 'Vérification modifiée' : `Analyse terminée : ${statusLabel(result.severity)} · ${sourceLabel(result.source)}`)
    } catch (e) { setToast(e.message) }
  }
  const removeItem = async () => {
    try { await anomalyChecksApi.remove(remove.id); setItems((old) => old.filter((x) => x.id !== remove.id)); setToast('Vérification supprimée') } catch (e) { setToast(e.message) }
    setRemove(null)
  }

  return (
    <div>
      <PageHeader crumb="Vérifications" title="Vérifications" subtitle="Analysez les exécutions et identifiez les comportements inhabituels." action="Nouvelle vérification" onAction={() => openCreate()} extra={<EngineChip status={engine.status} />} />
      <Stats items={[
        { label: 'Total', value: items.length },
        { label: 'Anomalies détectées', value: items.filter((x) => x.anomalyDetected).length },
        { label: 'Bloquantes', value: items.filter((x) => x.blocking).length },
        { label: 'Score IA moyen', value: iaAverage === null ? '—' : iaAverage.toFixed(2), caption: `${iaChecks.length} analyse(s) Isolation Forest` },
      ]} />
      <div className="m6-filters">
        <SearchInput value={query} onChange={setQuery} placeholder="Agent ID ou execution ID…" />
        <label className="m6-select"><select value={only ? 'detected' : 'all'} onChange={(e) => setOnly(e.target.value === 'detected')} aria-label="Portée"><option value="all">Toutes</option><option value="detected">Anomalies uniquement</option></select></label>
        <label className="m6-select"><select value={severity} onChange={(e) => setSeverity(e.target.value)} aria-label="Sévérité"><option value="ALL">Toutes les sévérités</option>{SEVERITIES.map((x) => <option key={x} value={x}>{statusLabel(x)}</option>)}</select></label>
        <label className="m6-select"><select value={source} onChange={(e) => setSource(e.target.value)} aria-label="Source"><option value="ALL">Toutes les sources</option>{SOURCES.map((x) => <option key={x} value={x}>{sourceLabel(x)}</option>)}</select></label>
      </div>
      {error && <ErrorBanner error={error} retry={load} />}
      {loading ? <Loading /> : (
        <div className="m6-card-grid">
          <CreateCard label="Créer une vérification" onClick={() => openCreate()} />
          {filtered.length ? filtered.map((item) => <CheckCard key={item.id} item={item} onEdit={() => setModal({ item, form: toCheckForm(item) })} onDelete={() => setRemove(item)} />) : <EmptyState />}
        </div>
      )}
      {modal && (
        <Modal title={modal.item ? 'Modifier la vérification' : 'Créer une vérification'} submitLabel={modal.item ? 'Enregistrer' : 'Analyser'} onClose={() => setModal(null)} onSubmit={save}>
          <CheckForm form={modal.form} editing={Boolean(modal.item)} onChange={(form) => setModal((old) => ({ ...old, form }))} />
        </Modal>
      )}
      {remove && <ConfirmDialog title="Supprimer cette vérification ?" onCancel={() => setRemove(null)} onConfirm={removeItem} />}
      <Toast message={toast} onDone={() => setToast('')} />
    </div>
  )
}
