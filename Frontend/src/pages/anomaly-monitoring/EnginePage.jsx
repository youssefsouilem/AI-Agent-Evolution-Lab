import { useState } from 'react'
import { anomalyEngineApi } from '../../services/monitoringApi'
import { useEngineStatus } from '../../hooks/useEngineStatus'
import { EngineChip, PageHeader, ErrorBanner } from '../../components/anomaly-monitoring/ui'
import '../../components/anomaly-monitoring/anomaly-monitoring.css'

export default function EnginePage() {
  const engine = useEngineStatus()
  const [form, setForm] = useState({ durationMs: '1500', tokensUsed: '200', retryCount: '0' })
  const [score, setScore] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const submit = async event => {
    event.preventDefault()
    if (busy) return
    setBusy(true); setError(null); setScore(null)
    try {
      const request = Object.fromEntries(Object.entries(form).map(([key, value]) => [key, Number(value)]))
      if (Object.values(request).some(value => !Number.isSafeInteger(value) || value < 0)) throw new Error('Saisissez des entiers positifs ou nuls.')
      setScore(await anomalyEngineApi.score(request))
    } catch (failure) { setError(failure) }
    finally { setBusy(false) }
  }
  return <div>
    <PageHeader crumb="Moteur IA" title="Moteur de détection" subtitle="Vérifiez la disponibilité du modèle Isolation Forest et analysez des métriques de test." extra={<EngineChip status={engine.status} />} />
    <button className="m6-secondary" onClick={engine.refresh}>Actualiser la connexion</button>
    {engine.status === 'down' && <p role="status">Le moteur Python est absent ou son modèle n’est pas chargé. Les contrôles M6 continuent avec les règles déterministes.</p>}
    {engine.status === 'unreachable' && <p role="alert">Le service M6 ou sa connexion au moteur est indisponible. Vérifiez le démarrage des services.</p>}
    <form className="m6-list-card" onSubmit={submit}>
      <h2>Tester des métriques</h2><p>Ce test appelle le moteur IA ; il ne crée pas de vérification enregistrée.</p>
      <div className="m6-detail-grid">{[['durationMs','Durée (ms)'],['tokensUsed','Tokens utilisés'],['retryCount','Nombre de reprises']].map(([key,label]) => <label key={key}>{label}<input required type="number" min="0" step="1" value={form[key]} onChange={event => setForm(previous => ({...previous,[key]:event.target.value}))} /></label>)}</div>
      <button className="m6-primary" disabled={busy || engine.status !== 'up'}>{busy ? 'Analyse…' : 'Analyser avec Isolation Forest'}</button>
    </form>
    {error && <ErrorBanner error={error} />}
    {score && <div className="m6-list-card" role="status"><h2>Résultat du moteur IA</h2><p>Score : {score.anomalyScore}</p><p>Seuil : {score.thresholdScore}</p><p>{score.outlier ? 'Profil inhabituel détecté' : 'Profil habituel'}</p><p>Modèle : {score.modelVersion}</p></div>}
  </div>
}
