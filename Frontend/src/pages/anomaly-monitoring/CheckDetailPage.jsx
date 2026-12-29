import { useCallback, useEffect, useState } from 'react'
import { ArrowLeft, Bell, Edit3, RefreshCw, Trash2 } from 'lucide-react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { alertsApi, anomalyChecksApi, modelVersionsApi } from '../../services/monitoringApi'
import { alertMessage, explain, formatDate, formatDuration, reasonLabel, sourceLabel, statusLabel } from '../../components/anomaly-monitoring/constants'
import { toCheckForm, toCheckPayload } from '../../components/anomaly-monitoring/checkFormUtils'
import CheckForm from '../../components/anomaly-monitoring/CheckForm'
import { ConfirmDialog, EmptyState, ErrorBanner, Loading, Modal, ScoreGauge, SeverityBadge, SourceBadge, Stats, StatusBadge, Toast } from '../../components/anomaly-monitoring/ui'
import '../../components/anomaly-monitoring/anomaly-monitoring.css'

export default function CheckDetailPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [item, setItem] = useState(null)
  const [linkedAlert, setLinkedAlert] = useState(null)
  const [model, setModel] = useState(null)
  const [tab, setTab] = useState('summary')
  const [error, setError] = useState(null)
  const [remove, setRemove] = useState(false)
  const [edit, setEdit] = useState(null)
  const [busy, setBusy] = useState(false)
  const [toast, setToast] = useState('')

  const load = useCallback(async () => {
    try {
      const result = await anomalyChecksApi.get(id)
      setItem(result)
      setError(null)
      setLinkedAlert(result.alertId ? await alertsApi.get(result.alertId).catch(() => null) : null)
      setModel(result.modelVersionId ? await modelVersionsApi.get(result.modelVersionId).catch(() => null) : null)
    } catch (e) { setError(e) }
  }, [id])
  useEffect(() => { setItem(null); setTab('summary'); load() }, [load])

  const removeItem = async () => {
    try { await anomalyChecksApi.remove(id); navigate('/monitoring/checks') } catch (e) { setToast(e.message); setRemove(false) }
  }
  // Editing metrics does not re-run detection on the backend: "Réanalyser" creates a fresh check
  // from the same metrics (rules + Isolation Forest with the currently active model).
  const reanalyse = async () => {
    setBusy(true)
    try {
      const result = await anomalyChecksApi.create({ ...toCheckPayload(toCheckForm(item)), modelVersionId: null })
      setToast('Nouvelle analyse effectuée')
      navigate(`/monitoring/checks/${result.id}`)
    } catch (e) { setToast(e.message) } finally { setBusy(false) }
  }
  const saveEdit = async () => {
    try { setItem(await anomalyChecksApi.update(id, toCheckPayload(edit.form))); setEdit(null); setToast('Vérification modifiée') } catch (e) { setToast(e.message) }
  }
  const alertAction = async (fn, message) => {
    try { setLinkedAlert(await fn(linkedAlert.id)); setToast(message) } catch (e) { setToast(e.message) }
  }

  if (error) return <ErrorBanner error={error} retry={load} />
  if (!item) return <Loading />
  const ia = item.source === 'ISOLATION_FOREST'
  const alertStatus = String(linkedAlert?.status || '').toUpperCase()

  return (
    <div>
      <div className="m6-detail-top">
        <Link className="m6-icon-button m6-back" to="/monitoring/checks" aria-label="Retour"><ArrowLeft size={19} /></Link>
        <div className="m6-card-icon"><Bell size={19} /></div>
        <div><p>Monitoring / Vérifications</p><h1>Vérification #{item.id}</h1></div>
        <div className="m6-detail-actions">
          <button className="m6-ghost" onClick={reanalyse} disabled={busy}><RefreshCw size={14} /> {busy ? 'Analyse…' : 'Réanalyser'}</button>
          <button className="m6-ghost" onClick={() => setEdit({ form: toCheckForm(item) })}><Edit3 size={14} /> Modifier</button>
          <button className="m6-danger" onClick={() => setRemove(true)}><Trash2 size={14} /> Supprimer</button>
          {item.alertId && <button className="m6-primary" onClick={() => setTab('alert')}>Voir l'alerte</button>}
        </div>
      </div>
      <div className="m6-tabs">
        <button className={tab === 'summary' ? 'active' : ''} onClick={() => setTab('summary')}>Résumé</button>
        <button className={tab === 'raw' ? 'active' : ''} onClick={() => setTab('raw')}>Données brutes</button>
        <button className={tab === 'alert' ? 'active' : ''} onClick={() => setTab('alert')}>Alerte liée</button>
      </div>

      {tab === 'summary' && <>
        <Stats items={[
          { label: 'Score d’anomalie', value: Number(item.anomalyScore || 0).toFixed(2) },
          { label: 'Sévérité', value: statusLabel(item.severity) },
          { label: 'Durée', value: formatDuration(item.durationMs) },
          { label: 'Tokens', value: item.tokensUsed ?? 0 },
          { label: 'Tentatives', value: item.retryCount ?? 0 },
        ]} />
        <div className="m6-detail-card">
          <h2>Pourquoi ce résultat ?</h2>
          <p className="m6-detail-note"><strong>{reasonLabel(item.reason)}.</strong> {explain(item)}</p>
          {ia
            ? <ScoreGauge score={item.anomalyScore} threshold={model?.thresholdScore} />
            : <p className="m6-hint">Score fixe attribué par la règle déclenchée : il n’est pas comparable au score Isolation Forest.</p>}
        </div>
        <div className="m6-detail-card m6-gap">
          <h2>Détails de la vérification</h2>
          <div className="m6-detail-grid">
            <div className="m6-detail-item">Source<strong><SourceBadge value={item.source} /> {sourceLabel(item.source)}</strong></div>
            <div className="m6-detail-item">Blocage<strong>{item.blocking ? 'Oui' : 'Non'}</strong></div>
            <div className="m6-detail-item">Statut d’exécution<strong><StatusBadge value={item.executionStatus} /></strong></div>
            <div className="m6-detail-item">Sévérité<strong><SeverityBadge value={item.severity} /></strong></div>
            <div className="m6-detail-item">Modèle<strong>{model ? `${model.name} (${model.algorithm})` : item.modelVersionId ? `#${item.modelVersionId}` : '—'}</strong></div>
            <div className="m6-detail-item">Agent / exécution<strong>#{item.agentId} · #{item.executionId}</strong></div>
            <div className="m6-detail-item">Vérifiée le<strong>{formatDate(item.checkedAt)}</strong></div>
          </div>
        </div>
      </>}

      {tab === 'raw' && <pre className="m6-detail-card m6-json">{JSON.stringify(item, null, 2)}</pre>}

      {tab === 'alert' && <div className="m6-detail-card">{linkedAlert ? <>
        <h2>{alertMessage(linkedAlert.message)}</h2>
        <div className="m6-alert-line"><SeverityBadge value={linkedAlert.severity} /><StatusBadge value={linkedAlert.status} /></div>
        <p className="m6-detail-note">
          Créée le {formatDate(linkedAlert.createdAt)}
          {linkedAlert.acknowledgedAt && ` · Acquittée le ${formatDate(linkedAlert.acknowledgedAt)}`}
          {linkedAlert.resolvedAt && ` · Résolue le ${formatDate(linkedAlert.resolvedAt)}`}
        </p>
        <div className="m6-row-actions">
          {alertStatus === 'OPEN' && <button className="m6-small-action" onClick={() => alertAction(alertsApi.acknowledge, 'Alerte acquittée')}>Acquitter</button>}
          {alertStatus !== 'RESOLVED' && <button className="m6-small-action" onClick={() => alertAction(alertsApi.resolve, 'Alerte résolue')}>Résoudre</button>}
          <Link className="m6-link-button" to="/monitoring/alerts">Toutes les alertes →</Link>
        </div>
      </> : <EmptyState text="Aucune alerte liée." />}</div>}

      {edit && <Modal title="Modifier la vérification" onClose={() => setEdit(null)} onSubmit={saveEdit}><CheckForm editing form={edit.form} onChange={(form) => setEdit({ form })} /></Modal>}
      {remove && <ConfirmDialog title="Supprimer cette vérification ?" onCancel={() => setRemove(false)} onConfirm={removeItem} />}
      <Toast message={toast} onDone={() => setToast('')} />
    </div>
  )
}
