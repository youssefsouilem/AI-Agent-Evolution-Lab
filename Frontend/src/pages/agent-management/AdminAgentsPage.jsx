import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { RefreshCw, Shield } from 'lucide-react'
import { adminArchiveAgent, adminDeleteAgent, getAgent, listAgents, listVersions, listExecutions } from '../../services/agentApi'
import { AgentStatusBadge, ErrorBanner, Loading, ReasonDialog } from '../../components/agent-management/ui'
import '../../components/agent-management/agent-management.css'
import './admin-agents.css'

export default function AdminAgentsPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [agents, setAgents] = useState([])
  const [versions, setVersions] = useState([])
  const [executions, setExecutions] = useState([])
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState('')
  const [owner, setOwner] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [action, setAction] = useState(null)
  const [busy, setBusy] = useState(false)
  const load = useCallback(async () => {
    setLoading(true); setError(null)
    try {
      if (id) {
        const results = await Promise.all([getAgent(id), listVersions(id), listExecutions(id, { size: 20 })])
        setAgents([results[0]]); setVersions(results[1]); setExecutions(results[2].items)
      } else { setAgents(await listAgents({ all: true })); setVersions([]); setExecutions([]) }
    } catch (failure) { setError(failure) }
    finally { setLoading(false) }
  }, [id])
  useEffect(() => { load() }, [load])
  async function apply(reason) {
    if (busy || !action) return
    setBusy(true)
    try {
      if (action.type === 'archive') await adminArchiveAgent(action.agent.id, reason)
      else await adminDeleteAgent(action.agent.id, reason)
      setAction(null)
      if (id && action.type === 'delete') navigate('/admin/agents')
      else await load()
    } catch (failure) { setError(failure); setAction(null) }
    finally { setBusy(false) }
  }
  const agent = id ? agents[0] : null
  const filtered = agents.filter(item => (!status || item.status === status) && (!owner || item.ownerId === owner)
    && `${item.name} ${item.description || ''} ${item.ownerId}`.toLowerCase().includes(search.toLowerCase()))
  const actions = item => <div className="m1-admin-row-actions">
    {!id && <Link className="m1-ghost-sm" to={`/admin/agents/${item.id}`}>Inspecter</Link>}
    <button className="m1-ghost-sm" disabled={busy || item.status === 'ARCHIVED'} onClick={() => setAction({ type: 'archive', agent: item })}>Archiver</button>
    <button className="m1-ghost-sm" disabled={busy} onClick={() => setAction({ type: 'delete', agent: item })}>Supprimer</button>
  </div>
  return <div className="m1-admin-dashboard">
    <div className="m1-breadcrumb">Administration <span>/</span> <Link to="/admin/agents">Supervision des agents</Link>{id && ' / Inspection'}</div>
    <div className="m1-page-head"><div><h1>{id ? 'Inspection de l’agent' : 'Supervision des agents'}</h1>
      <p>{id ? 'Configuration enregistrée et historique en consultation.' : 'Agents de tous les propriétaires. Les actions de contrôle sont consignées dans l’audit.'}</p></div>
      <button className="m1-ghost" disabled={loading} onClick={load}><RefreshCw size={15} /> Actualiser</button></div>
    {error && <ErrorBanner error={error} retry={load} />}
    {loading ? <Loading label="Chargement de la supervision…" /> : id ? agent && <>
      <section className="m1-admin-panel"><div className="m1-admin-provider-heading"><h2>{agent.name}</h2><AgentStatusBadge status={agent.status} /></div>
        <p>Propriétaire : <strong>{agent.ownerId}</strong> · Identifiant : {agent.id}</p><p>{agent.description || 'Aucune description.'}</p>
        <p className="m1-admin-note"><Shield size={16} /> Consultation administrative. La construction et les tests interactifs appartiennent à l’espace utilisateur.</p>
        {actions(agent)}
      </section>
      <section className="m1-admin-panel" style={{ marginTop: 20 }}><h2>Versions et configuration</h2>
        {!versions.length && <p>Aucune version enregistrée. Cet agent n’est pas prêt à être exécuté.</p>}
        {versions.map(version => <details className="m1-admin-version" key={version.id} open={version.active}>
          <summary>Version {version.versionNumber} · {version.provider} / {version.model} · {version.active ? 'Active' : 'Inactive'}</summary>
          <p>Température : {version.configuration?.temperature ?? '—'} · Max tokens : {version.configuration?.maxTokens ?? '—'} · Délai : {version.configuration?.timeoutSeconds ?? '—'} s</p>
          <strong>Instructions système</strong><pre>{version.systemPrompt || 'Instructions absentes : configuration à compléter par le propriétaire.'}</pre>
          <p>Outils autorisés : {version.configuration?.allowedToolIds?.join(', ') || 'Aucun'}</p>
        </details>)}
      </section>
      <section className="m1-admin-panel" style={{ marginTop: 20 }}><h2>Exécutions récentes</h2>
        {!executions.length ? <p>Aucune exécution.</p> : <div className="m1-table-wrapper"><table className="m1-table"><thead><tr><th>ID</th><th>Statut</th><th>Durée</th><th>Tokens</th><th>Erreur</th></tr></thead>
          <tbody>{executions.map(run => <tr key={run.id}><td>{run.id}</td><td>{run.status}</td><td>{run.durationMs ?? '—'} ms</td><td>{run.totalTokens ?? '—'}</td><td>{run.errorCode || '—'}</td></tr>)}</tbody></table></div>}
        <Link to={`/admin/agent-executions?agentId=${agent.id}`}>Consulter le journal de cet agent →</Link>
      </section>
    </> : <>
      <div className="m1-admin-summary"><article><span>Agents supervisés</span><strong>{agents.length}</strong></article>
        <article><span>Actifs</span><strong>{agents.filter(item => item.status === 'ACTIVE').length}</strong></article>
        <article><span>Propriétaires</span><strong>{new Set(agents.map(item => item.ownerId)).size}</strong></article></div>
      <div className="m1-filters"><input className="m1-input" aria-label="Rechercher un agent ou propriétaire" placeholder="Nom, description ou propriétaire…" value={search} onChange={event => setSearch(event.target.value)} />
        <select className="m1-select" aria-label="Statut des agents" value={status} onChange={event => setStatus(event.target.value)}><option value="">Tous les statuts</option><option value="ACTIVE">Actifs</option><option value="DRAFT">Brouillons</option><option value="ARCHIVED">Archivés</option></select>
        <select className="m1-select" aria-label="Propriétaire des agents" value={owner} onChange={event => setOwner(event.target.value)}><option value="">Tous les propriétaires</option>{[...new Set(agents.map(item => item.ownerId))].sort().map(value => <option key={value}>{value}</option>)}</select>
      </div>
      <div className="m1-table-wrapper"><table className="m1-table"><thead><tr><th>Agent</th><th>Propriétaire</th><th>Statut</th><th>Dernière modification</th><th>Actions administratives</th></tr></thead>
        <tbody>{filtered.map(item => <tr key={item.id}><td><Link to={`/admin/agents/${item.id}`}><strong>{item.name}</strong></Link><small className="m1-admin-agent-description">{item.description}</small></td>
          <td>{item.ownerId}</td><td><AgentStatusBadge status={item.status} /></td><td>{item.updatedAt ? new Date(item.updatedAt).toLocaleDateString('fr-FR') : '—'}</td><td>{actions(item)}</td></tr>)}</tbody></table>
        {!filtered.length && <p>Aucun agent ne correspond aux filtres.</p>}
      </div>
    </>}
    {action && <ReasonDialog title={`${action.type === 'archive' ? 'Archiver' : 'Supprimer'} « ${action.agent.name} »`}
      message="Indiquez le motif de cette action administrative. Il sera conservé dans le journal d’audit."
      confirmLabel={busy ? 'Traitement…' : action.type === 'archive' ? 'Archiver' : 'Supprimer définitivement'} onConfirm={apply} onCancel={() => !busy && setAction(null)} />}
  </div>
}
