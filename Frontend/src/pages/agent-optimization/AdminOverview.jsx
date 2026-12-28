import { Link } from 'react-router-dom';
import { Activity, AlertTriangle, Clock, ListChecks } from 'lucide-react';
import PageHeader from '../../components/agent-optimization/PageHeader.jsx';
import Loader from '../../components/agent-optimization/Loader.jsx';
import usePolling from '../../components/agent-optimization/usePolling.js';
import KpiCard from '../../components/agent-optimization/KpiCard.jsx';
import StudyTable from '../../components/agent-optimization/StudyTable.jsx';
import useStudyActions from '../../components/agent-optimization/useStudyActions.jsx';
import { getHealth, getStats, listStudies } from '../../services/optimizationApi.js';

const SEG = [['completed', 'Terminées', 'var(--success-dot)'], ['running', 'En cours', 'var(--info-dot)'], ['pending', 'En attente', 'var(--neutral-dot)'], ['failed', 'En échec', 'var(--danger-dot)'], ['cancelled', 'Arrêtées', 'var(--cancel-dot)']];

export default function AdminOverview() {
  const stats = usePolling(getStats, { interval: 5000 });
  const health = usePolling(getHealth, { interval: 10000 });
  const attn = usePolling(() => listStudies({ needsAttention: true, size: 20 }), { interval: 5000 });
  const { request, dialogs } = useStudyActions({ onChanged: () => { stats.reload(); attn.reload(); } });
  if (!stats.data) return <Loader />;
  const st = stats.data;
  const bad = (health.data?.services || []).filter((s) => s.status !== 'UP');
  return (
    <>
      <PageHeader title="Vue d'ensemble" subtitle="Activité des optimisations de tous les utilisateurs." />
      {bad.length > 0 && <div className="ui-banner tone-warning"><AlertTriangle size={18} /><span className="ui-banner-text"><strong>Un service est perturbé :</strong> {bad.map((b) => b.name).join(', ')}.</span><Link to="/optimizations/admin/services">Voir les services</Link></div>}
      <div className="opt-kpis">
        <KpiCard icon={ListChecks} label="Optimisations" value={st.total} />
        <KpiCard icon={Activity} label="En cours" value={st.running} />
        <KpiCard icon={Clock} label="En attente" value={st.pending} />
        <KpiCard icon={AlertTriangle} label="En échec" value={st.failed} tone={st.failed ? 'danger' : undefined} />
      </div>
      <div className="ui-card"><div className="ui-card-title"><h2>Répartition par statut</h2></div>
        <div style={{ display: 'flex', height: 14, borderRadius: 99, overflow: 'hidden', background: 'var(--border)' }} role="img" aria-label="Répartition par statut">
          {SEG.map(([k, , c]) => st[k] > 0 && <div key={k} style={{ width: `${(st[k] / st.total) * 100}%`, background: c }} />)}</div>
        <div style={{ display: 'flex', gap: 18, flexWrap: 'wrap', marginTop: 12 }}>
          {SEG.map(([k, l, c]) => <span key={k} className="ui-small"><span style={{ display: 'inline-block', width: 10, height: 10, borderRadius: 3, background: c, marginRight: 6 }} />{l} · <strong>{st[k]}</strong></span>)}</div></div>
      <div className="ui-card"><div className="ui-card-title"><h2>À traiter</h2><Link to="/optimizations/admin/studies">Toutes les études</Link></div>
        {attn.data?.content.length ? <StudyTable admin studies={attn.data.content} onAction={request} /> : <p className="ui-muted">Rien à traiter pour le moment 🎉</p>}</div>
      {dialogs}
    </>
  );
}
