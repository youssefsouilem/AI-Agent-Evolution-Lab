import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { RefreshCw } from 'lucide-react'
import { anomalyChecksApi, alertsApi, modelVersionsApi } from '../../services/monitoringApi'
import { useEngineStatus } from '../../hooks/useEngineStatus'
import { formatDate, reasonLabel } from '../../components/anomaly-monitoring/constants'
import { AlertRow, EmptyState, EngineChip, ErrorBanner, InfoBanner, ListCard, Loading, PageHeader, SectionHeader, SeverityBadge, SourceBadge, Stats, Toast } from '../../components/anomaly-monitoring/ui'
import '../../components/anomaly-monitoring/anomaly-monitoring.css'

export default function DashboardPage() {
  const navigate = useNavigate()
  const engine = useEngineStatus()
  const [data, setData] = useState({ checks: [], alerts: [], models: [], summary: {} })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [syncing, setSyncing] = useState(false)
  const [toast, setToast] = useState('')

  const load = useCallback(async (quiet = false) => {
    if (!quiet) setLoading(true)
    try {
      const [checks, alerts, models, summary] = await Promise.all([anomalyChecksApi.detected(), alertsApi.list(), modelVersionsApi.active(), anomalyChecksApi.summary()])
      setData({ checks, alerts, models, summary })
      setError(null)
    } catch (e) {
      setError(e)
    } finally {
      setLoading(false)
    }
  }, [])
  useEffect(() => { load() }, [load])

  const sync = async () => {
    setSyncing(true)
    try {
      const model = await modelVersionsApi.sync()
      setToast(`Modèle « ${model.name} » synchronisé et activé`)
      await load(true)
    } catch (e) {
      setToast(e.message)
    } finally {
      setSyncing(false)
      engine.refresh()
    }
  }

  const { summary } = data
  const model = data.models[0]
  const openAlerts = data.alerts.filter((x) => ['OPEN', 'ACKNOWLEDGED'].includes(String(x.status).toUpperCase()))

  return (
    <div>
      <PageHeader crumb="Tableau de bord" title="Bienvenue dans Monitoring" subtitle="Surveillez les exécutions de vos agents, les alertes et les modèles de détection." action="Nouvelle vérification" onAction={() => navigate('/monitoring/checks?new=1')} extra={<EngineChip status={engine.status} />} />
      <InfoBanner />
      {error && <ErrorBanner error={error} retry={() => load()} />}
      {loading ? <Loading /> : <>
        <Stats items={[
          { label: 'Vérifications', value: summary.totalChecks },
          { label: 'Anomalies détectées', value: summary.detectedAnomalies, caption: `${summary.minor ?? 0} à vérifier · ${summary.critical ?? 0} critique(s)` },
          { label: 'Critiques', value: summary.critical },
          { label: 'Alertes à traiter', value: openAlerts.length },
        ]} />

        <section className="m6-section">
          <SectionHeader title="Moteur de détection" />
          <div className="m6-detail-card">
            <div className="m6-engine-head">
              <EngineChip status={engine.status} />
              <Link className="m6-link-button" to="/monitoring/engine">Tester le moteur →</Link>
              <button className="m6-ghost" onClick={sync} disabled={syncing || engine.status !== 'up'} title={engine.status === 'up' ? 'Enregistrer le modèle chargé par le moteur Python' : 'Le moteur Python doit être en ligne'}>
                <RefreshCw size={14} />{syncing ? 'Synchronisation…' : 'Synchroniser le modèle'}
              </button>
            </div>
            {model ? (
              <div className="m6-detail-grid">
                <div className="m6-detail-item">Modèle actif<strong>{model.name}</strong></div>
                <div className="m6-detail-item">Algorithme<strong>{model.algorithm}</strong></div>
                <div className="m6-detail-item">Seuil d’anomalie<strong>{model.thresholdScore ?? '—'}</strong></div>
                <div className="m6-detail-item">Contamination<strong>{model.contamination ?? '—'}</strong></div>
                <div className="m6-detail-item">Features<strong>{model.features || '—'}</strong></div>
                <div className="m6-detail-item">Entraîné le<strong>{formatDate(model.trainedAt)}</strong></div>
              </div>
            ) : <p className="m6-detail-note">Aucun modèle actif. Démarrez le moteur Python puis cliquez sur « Synchroniser le modèle ».</p>}
            <p className="m6-detail-note">La console permet de tester le moteur Python : les règles déterministes sont évaluées en premier, puis Isolation Forest calcule un score si nécessaire. Les vérifications enregistrées sont gérées et évaluées par le service Java.</p>
          </div>
        </section>

        <section className="m6-section">
          <SectionHeader title="Anomalies récentes" count={`${data.checks.length} anomalie(s)`} />
          <ListCard>{data.checks.slice(0, 6).length ? data.checks.slice(0, 6).map((item) => (
            <div className="m6-list-row" key={item.id}>
              <div className="m6-card-icon m6-icon-red">!</div>
              <div className="m6-row-content"><strong>Agent #{item.agentId} · Exécution #{item.executionId}</strong><small>{reasonLabel(item.reason)}</small></div>
              <SeverityBadge value={item.severity} /><SourceBadge value={item.source} />
              <Link className="m6-link-button" to={`/monitoring/checks/${item.id}`}>Ouvrir →</Link>
            </div>
          )) : <EmptyState text="Aucune anomalie récente." />}</ListCard>
        </section>

        <section className="m6-section">
          <SectionHeader title="Alertes à traiter" count={`${openAlerts.length} alerte(s)`} />
          <ListCard>{openAlerts.length ? openAlerts.slice(0, 5).map((item) => <AlertRow key={item.id} item={item} />) : <EmptyState text="Aucune alerte à traiter." />}</ListCard>
          {openAlerts.length > 0 && <p className="m6-more"><Link className="m6-link-button" to="/monitoring/alerts">Gérer les alertes →</Link></p>}
        </section>
      </>}
      <Toast message={toast} onDone={() => setToast('')} />
    </div>
  )
}
