import { useCallback, useEffect, useState } from 'react'
import { Activity, RefreshCw } from 'lucide-react'
import { adminCheckProvider, adminOutboxStatus, getM1Health, listLlmModels } from '../../services/agentApi'
import { ErrorBanner } from '../../components/agent-management/ui'
import '../../components/agent-management/agent-management.css'
import './admin-agents.css'

const reasons = {
  PROVIDER_QUOTA_EXCEEDED: 'Crédits épuisés. Recharger le compte fournisseur ou choisir un autre fournisseur.',
  PROVIDER_RATE_LIMITED: 'Limite de requêtes ou quota fournisseur atteint. Vérifier son tableau de bord.',
  MODEL_NOT_AVAILABLE: 'Modèle absent ou non autorisé. Vérifier le modèle configuré dans M1.',
  PROVIDER_AUTH_FAILED: 'Clé API refusée. Vérifier le secret côté serveur.',
  PROVIDER_NOT_CONFIGURED: 'Clé API ou fournisseur non configuré côté serveur.',
  TIMEOUT: 'Le fournisseur a dépassé le délai de réponse.',
  EMPTY_RESPONSE: 'Le fournisseur a répondu sans texte exploitable.',
  OUTPUT_TRUNCATED: 'Limite de tokens atteinte avant la réponse. Augmenter Max tokens.',
  PROVIDER_UNAVAILABLE: 'Fournisseur temporairement indisponible ou problème réseau.',
}

export default function AdminServicesPage() {
  const [health, setHealth] = useState({ status: 'CHECKING' })
  const [providers, setProviders] = useState([])
  const [outbox, setOutbox] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [checks, setChecks] = useState({})
  const [checking, setChecking] = useState({})
  const load = useCallback(async () => {
    setLoading(true)
    const results = await Promise.allSettled([getM1Health(), listLlmModels(), adminOutboxStatus()])
    setHealth(results[0].status === 'fulfilled' ? results[0].value : { status: 'UNREACHABLE' })
    if (results[1].status === 'fulfilled') setProviders(results[1].value)
    if (results[2].status === 'fulfilled') setOutbox(results[2].value)
    setError(results.find(result => result.status === 'rejected')?.reason || null)
    setLoading(false)
  }, [])
  useEffect(() => { load() }, [load])
  async function check(provider) {
    setChecking(previous => ({ ...previous, [provider]: true }))
    try {
      const result = await adminCheckProvider(provider)
      setChecks(previous => ({ ...previous, [provider]: { ...result, checkedAt: new Date().toLocaleTimeString('fr-FR') } }))
    } catch (failure) {
      setChecks(previous => ({ ...previous, [provider]: { ok: false, message: failure.message } }))
    } finally { setChecking(previous => ({ ...previous, [provider]: false })) }
  }
  return <div className="m1-admin-dashboard m1-ai-settings">
    <div className="m1-breadcrumb">Administration <span>/</span> Réglages et diagnostic IA</div>
    <div className="m1-page-head">
      <div><h1>Réglages et diagnostic IA</h1><p>Vérifiez la connexion de vos fournisseurs de modèles.</p></div>
      <button className="m1-ghost" onClick={load} disabled={loading}><RefreshCw size={16} /> Actualiser</button>
    </div>
    {error && <ErrorBanner error={error} retry={load} />}
    <div className="m1-ai-overview">
      <span><Activity size={15} /> Service agents <strong>{loading ? 'Vérification…' : health.status === 'UP' ? 'Opérationnel' : health.status === 'DOWN' ? 'Alerte de santé' : 'Injoignable'}</strong></span>
      <span>{providers.filter(provider => provider.available).length} / {providers.length} fournisseurs configurés</span>
    </div>
    <section className="m1-admin-panel">
      <h2>Fournisseurs IA</h2>
      <p className="m1-ai-hint">Les tests effectuent un appel réel au modèle et peuvent consommer des crédits.</p>
      <div className="m1-ai-provider-list">
        {providers.map(provider => {
          const id = provider.id || provider.provider
          const result = checks[id]
          const model = provider.models?.find(item => item.recommended) || provider.models?.[0]
          return <article className="m1-ai-provider" key={id}>
            <div className="m1-ai-provider-name"><h3>{provider.label}</h3><span>{model?.id || 'Aucun modèle'}</span></div>
            <div className="m1-ai-provider-status" role="status">
              <span className={`m1-admin-pill ${result ? result.ok ? 'success' : 'failure' : ''}`}>
                {checking[id] ? 'Test en cours…' : result ? result.ok ? 'Connecté' : 'À vérifier' : provider.available ? 'Non testé' : 'Non configuré'}
              </span>
              {result?.ok && <small>{result.latencyMs} ms</small>}
            </div>
            <button className="m1-ghost" disabled={checking[id] || !provider.available} onClick={() => check(id)}>
              {checking[id] ? 'Test…' : 'Tester'}<span className="m1-ai-sr-only"> {provider.label}</span>
            </button>
            {result && !result.ok && <p className="m1-ai-result" role="status">{result.message || reasons[result.errorCode] || `Échec : ${result.errorCode || 'cause inconnue'}`}</p>}
            {!provider.available && provider.reason && <p className="m1-ai-result">{provider.reason}</p>}
            {result?.checkedAt && <small className="m1-ai-last-check">Dernier test à {result.checkedAt}</small>}
          </article>
        })}
      </div>
    </section>
    {outbox && <details className="m1-ai-technical">
      <summary>Événements et détails techniques{outbox.failed > 0 && <span>{outbox.failed} en échec</span>}</summary>
      <div><strong>Transmission RabbitMQ</strong><p>{outbox.pending} en attente · {outbox.sent} envoyés · {outbox.failed} en échec.</p>
        {outbox.failed > 0 && <p>Vérifiez le démarrage et la configuration de RabbitMQ. Ces échecs déclenchent l’alerte de santé du service.</p>}</div>
    </details>}
    <p className="m1-admin-note">Les clés API restent sur le serveur. « Non testé » ne garantit pas l’accès au modèle.</p>
  </div>
}
