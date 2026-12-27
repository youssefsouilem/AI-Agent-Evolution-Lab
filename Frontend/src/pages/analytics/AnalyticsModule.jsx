import { useCallback, useEffect, useState } from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import { Activity, Database, GitBranch, RefreshCw, ShieldCheck } from 'lucide-react';
import { useAuth } from '../../components/common/AuthContext';
import { analyticsRequest } from '../../services/analyticsApi';
import { HistoryView } from './HistoryView';
import { RelationsView } from './RelationsView';
import { SourcesView } from './SourcesView';
import { AssistantView, ReportsView } from './ReportsView';
import { CollectionStatus } from './CollectionStatus';
import { Empty, ErrorNotice, exportJSON, SOURCES } from './shared';
import './analytics.css';

export default function AnalyticsModule() {
  const { isAdmin, user } = useAuth();
  const location = useLocation();
  const root = isAdmin ? '/admin/analytics' : '/analytics';
  const last = location.pathname.split('/').filter(Boolean).at(-1);
  const section = ['history', 'relations', 'assistant', 'sources', 'reports'].includes(last) ? last : 'overview';
  const scope = isAdmin ? 'platform' : 'mine';
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [revision, setRevision] = useState(0);
  const refresh = useCallback(() => setRevision(value => value + 1), []);

  useEffect(() => {
    const controller = new AbortController();
    setEvents([]); setError('');
    if (!['history', 'overview'].includes(section)) { setLoading(false); return; }
    setLoading(true);
    analyticsRequest(`/api/${isAdmin ? 'audit' : 'history'}?scope=${scope}`, { signal: controller.signal })
      .then(data => {
        const items = Array.isArray(data) ? data : data.items;
        if (!Array.isArray(items)) throw new Error('La liste des événements reçue est invalide.');
        if (!controller.signal.aborted) setEvents(items.map(item => ({ ...item, id: String(item.id ?? item.eventId) })));
      })
      .catch(e => { if (!controller.signal.aborted) setError(e.message); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [scope, section, revision, isAdmin, user.id]);

  if (isAdmin !== location.pathname.startsWith('/admin/')) return <Navigate to={`${root}${section === 'overview' ? '' : `/${section}`}`} replace />;
  if (section === 'sources' && !isAdmin) return <Navigate to={root} replace />;
  const titles = isAdmin
    ? { overview: 'Centre de contrôle des données', history: 'Audit & traçabilité', relations: 'Gestion du graphe de connaissances', assistant: 'Analyse transversale IA', sources: 'Sources & règles de collecte', reports: 'Rapports de la plateforme' }
    : { overview: 'Mon espace de résultats', history: 'Mon historique d’activité', relations: 'Explorer les relations', assistant: 'Comprendre mes données', reports: 'Mes rapports' };

  return <div className={`m7-page ${isAdmin ? 'm7-admin' : 'm7-user'}`}>
    <header className="m7-heading"><div><span className="m7-eyebrow">{isAdmin ? 'ADMINISTRATION · PILOTAGE M7' : 'MON ESPACE · EVOLUTION LAB'}</span><h1>{titles[section]}</h1><p>{isAdmin ? 'Supervisez la collecte, contrôlez la qualité des liens et auditez les événements de tous les services.' : 'Consultez votre activité, explorez ses relations et conservez vos analyses.'}</p></div><button onClick={refresh} disabled={loading}><RefreshCw size={16} /> Actualiser</button></header>
    {isAdmin && <div className="m7-admin-strip"><ShieldCheck size={18} /><span>Administration des données</span><Link to={`${root}/sources`}>Gérer les sources</Link><Link to={`${root}/history`}>Auditer les événements</Link></div>}
    <ErrorNotice message={error} retry={refresh} />
    {isAdmin && ['overview', 'sources'].includes(section) && <CollectionStatus refresh={refresh} />}
    {loading && <p className="m7-loading" role="status">Chargement des événements…</p>}
    {section === 'overview' && <Overview events={events} ready={!error && !loading} isAdmin={isAdmin} root={root} />}
    {section === 'history' && <HistoryView events={events} isAdmin={isAdmin} refresh={refresh} />}
    {section === 'relations' && <RelationsView key={`${scope}-${revision}`} isAdmin={isAdmin} scope={scope} root={root} />}
    {section === 'sources' && <SourcesView key={revision} />}
    {section === 'assistant' && <AssistantView key={scope} isAdmin={isAdmin} scope={scope} />}
    {section === 'reports' && <ReportsView key={`${scope}-${revision}`} scope={scope} isAdmin={isAdmin} />}
  </div>;
}

function Overview({ events, ready, isAdmin, root }) {
  const scores = events.filter(e => Number.isFinite(e.score));
  const average = scores.length ? `${Math.round(scores.reduce((sum, e) => sum + e.score, 0) / scores.length)} / 100` : '—';
  const stats = isAdmin
    ? [[Database, 'Événements chargés', events.length], [Activity, 'Sources représentées', new Set(events.map(e => e.source)).size], [ShieldCheck, 'Échecs de sécurité reçus', events.filter(e => e.verdict === 'FAIL').length], [GitBranch, 'Corrélations identifiées', new Set(events.map(e => e.correlationId).filter(Boolean)).size]]
    : [[Activity, 'Mes événements', events.length], [ShieldCheck, 'Mon score moyen', average], [Database, 'Services représentés', new Set(events.map(e => e.source)).size]];
  return <>
    <div className="m7-stats">{stats.map(([Icon, label, value]) => <article key={label}><Icon size={20} /><span>{label}</span><strong>{ready ? value : '—'}</strong></article>)}</div>
    {isAdmin ? <>
      <section className="m7-panel"><div className="m7-section-head"><div><h2>Couverture des microservices</h2><p>Événements dans les données chargées. Ce compteur ne mesure pas la disponibilité d’un service.</p></div><Link to={`${root}/sources`}>Configurer la collecte →</Link></div><div className="m7-service-grid">{SOURCES.map(({ id, label }) => <article key={id}><span className="m7-chip">{id}</span><h3>{label}</h3><strong>{ready ? events.filter(e => e.source === id).length : '—'}</strong><small> événements reçus</small></article>)}</div></section>
      <div className="m7-columns"><section className="m7-panel"><h2>Contrôler les connaissances</h2><p>Inspectez les liens, leurs preuves et les corrections manuelles.</p><Link className="m7-primary" to={`${root}/relations`}>Gérer le graphe <GitBranch size={16} /></Link></section><section className="m7-panel"><h2>Administrer les sources</h2><p>Déclarez les services émetteurs et les types d’événements acceptés par l’API REST M7.</p><Link className="m7-primary" to={`${root}/sources`}>Sources et règles <Database size={16} /></Link></section></div>
    </> : <div className="m7-columns"><section className="m7-panel"><span className="m7-eyebrow">EXPLORER</span><h2>Retrouver le fil de votre activité</h2><p>Les événements de tous les services auxquels vous avez accès, dans leur ordre réel.</p><Link className="m7-primary" to={`${root}/history`}>Ouvrir mon historique →</Link></section><section className="m7-panel"><span className="m7-eyebrow">COMPRENDRE</span><h2>Une réponse, avec ses preuves</h2><p>Posez une question sur vos résultats et retrouvez les événements qui la justifient.</p><Link className="m7-primary" to={`${root}/assistant`}>Poser une question →</Link></section></div>}
    <section className="m7-panel"><div className="m7-section-head"><h2>{isAdmin ? 'Dernières traces de la plateforme' : 'Mon activité récente'}</h2><Link to={`${root}/history`}>Tout consulter →</Link></div>{!events.length ? <Empty text="Aucun événement reçu. Les données apparaîtront après connexion du service M7." /> : <div className="m7-recent">{events.slice(0, 5).map(e => <div key={e.id}><span className="m7-chip">{e.source}</span><strong>{e.type}</strong><small>{e.id}</small></div>)}</div>}<button onClick={() => exportJSON('evenements-m7.json', events)} disabled={!events.length}>Exporter les événements chargés</button></section>
  </>;
}
