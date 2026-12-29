import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { RefreshCw } from 'lucide-react'
import { getExecution, listAgents, listAllExecutions } from '../../services/agentApi'
import { ErrorBanner, Loading } from '../../components/agent-management/ui'
import '../../components/agent-management/agent-management.css'
import './admin-agents.css'

export default function AdminExecutionsPage() {
  const [params] = useSearchParams()
  const [agentId, setAgentId] = useState(params.get('agentId') || '')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [agents, setAgents] = useState([])
  const [runs, setRuns] = useState([])
  const [total, setTotal] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [detail, setDetail] = useState(null)
  useEffect(() => { listAgents({ all: true }).then(setAgents).catch(setError) }, [])
  const load = useCallback(async () => {
    setLoading(true)
    try {
      const result = await listAllExecutions({ all: true, agentId: agentId || undefined, status: status || undefined, page, size: 20 })
      setRuns(result.items); setTotal(result.totalCount); setError(null)
    } catch (failure) { setError(failure) }
    finally { setLoading(false) }
  }, [agentId, status, page])
  useEffect(() => { load() }, [load])
  async function inspect(run) { try { setDetail(await getExecution(run.agentId, run.id)) } catch (failure) { setError(failure) } }
  return <div className="m1-admin-dashboard">
    <div className="m1-breadcrumb">Administration <span>/</span> Exécutions et erreurs</div>
    <div className="m1-page-head"><div><h1>Exécutions et erreurs</h1><p>Journal global des appels des agents : statut, fournisseur, tokens et diagnostic.</p></div><button className="m1-ghost" disabled={loading} onClick={load}><RefreshCw size={15} /> Actualiser</button></div>
    {error && <ErrorBanner error={error} retry={load} />}
    <div className="m1-filters"><select className="m1-select" aria-label="Filtrer les exécutions par agent" value={agentId} onChange={event => { setAgentId(event.target.value); setPage(0) }}><option value="">Tous les agents</option>{agents.map(agent => <option key={agent.id} value={agent.id}>{agent.name} · {agent.ownerId}</option>)}</select>
      <select className="m1-select" aria-label="Filtrer les exécutions par statut" value={status} onChange={event => { setStatus(event.target.value); setPage(0) }}><option value="">Tous les statuts</option><option value="FAILED">Échecs</option><option value="COMPLETED">Réussies</option><option value="RUNNING">En cours</option></select><span>{total} exécution(s)</span></div>
    {loading ? <Loading label="Chargement des exécutions…" /> : <div className="m1-table-wrapper"><table className="m1-table"><thead><tr><th>Agent</th><th>Statut</th><th>Date</th><th>Durée</th><th>Tokens</th><th>Erreur</th><th>Détails</th></tr></thead>
      <tbody>{runs.map(run => <tr key={run.id}><td><Link to={`/admin/agents/${run.agentId}`}>{agents.find(agent => agent.id === run.agentId)?.name || `Agent ${run.agentId}`}</Link></td><td>{run.status}</td><td>{new Date(run.startedAt).toLocaleString('fr-FR')}</td><td>{run.durationMs ?? '—'} ms</td><td>{run.totalTokens ?? '—'}</td><td>{run.errorCode || '—'}</td><td><button className="m1-ghost-sm" onClick={() => inspect(run)}>Inspecter</button></td></tr>)}</tbody></table>{!runs.length && <p>Aucune exécution pour ces critères.</p>}</div>}
    <div className="m1-admin-row-actions" style={{ marginTop: 18 }}><button className="m1-ghost" disabled={page === 0 || loading} onClick={() => setPage(value => value - 1)}>Précédent</button><span>Page {page + 1}</span><button className="m1-ghost" disabled={(page + 1) * 20 >= total || loading} onClick={() => setPage(value => value + 1)}>Suivant</button></div>
    {detail && <section className="m1-admin-panel" style={{ marginTop: 20 }}><div className="m1-admin-provider-heading"><h2>Exécution {detail.id}</h2><button className="m1-ghost-sm" onClick={() => setDetail(null)}>Fermer</button></div>
      <p>{detail.provider} / {detail.modelUsed} · {detail.status}</p><p>{detail.errorCode} {detail.errorMessage}</p>
      <strong>Entrée</strong><pre>{detail.input || detail.inputPreview || '—'}</pre><strong>Sortie</strong><pre>{detail.output || 'Aucune sortie.'}</pre>
    </section>}
  </div>
}
