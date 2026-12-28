import { Link, Navigate } from 'react-router-dom';
import { Activity, CheckCircle2, ListChecks, Plus, Trophy, Sparkles } from 'lucide-react';
import { useAuth } from '../../components/common/AuthContext';
import PageHeader from '../../components/agent-optimization/PageHeader.jsx';
import Loader from '../../components/agent-optimization/Loader.jsx';
import EmptyState from '../../components/agent-optimization/EmptyState.jsx';
import usePolling from '../../components/agent-optimization/usePolling.js';
import KpiCard from '../../components/agent-optimization/KpiCard.jsx';
import StudyCard from '../../components/agent-optimization/StudyCard.jsx';
import { fmtGain, gainOf } from '../../components/agent-optimization/format.js';
import { listStudies } from '../../services/optimizationApi.js';

export default function OptimizationHome() {
  const { user, isAdmin } = useAuth();
  const { data, loading } = usePolling(() => listStudies({ size: 100, mine: true }), { interval: 5000, deps: [user.id], enabled: !isAdmin });
  if (isAdmin) return <Navigate to="/optimizations/admin" replace />;
  if (loading && !data) return <Loader />;
  const all = data?.content || [];
  const running = all.filter((s) => s.status === 'RUNNING' || s.status === 'PENDING');
  const done = all.filter((s) => s.status === 'COMPLETED');
  const bestGain = Math.max(0, ...all.map((s) => gainOf(s) ?? 0));
  return (
    <>
      <PageHeader title={'Optimisation'} subtitle="Améliorez vos agents automatiquement : testez des réglages, gardez le meilleur."
        actions={<Link className="ui-btn ui-btn-primary" to="/optimizations/new"><Plus size={18} />Nouvelle optimisation</Link>} />
      <div className="opt-kpis">
        <KpiCard icon={ListChecks} label="Optimisations" value={all.length} />
        <KpiCard icon={Activity} label="En cours" value={running.length} />
        <KpiCard icon={CheckCircle2} label="Terminées" value={done.length} />
        <KpiCard icon={Trophy} label="Meilleur gain" value={bestGain ? fmtGain(bestGain) : '—'} />
      </div>
      {all.length === 0 ? (
        <div className="ui-card"><EmptyState icon={Sparkles} title="Aucune optimisation pour le moment" text="Lancez votre première optimisation en quelques clics."
          action={<Link className="ui-btn ui-btn-primary" to="/optimizations/new"><Plus size={18} />Nouvelle optimisation</Link>} /></div>
      ) : (
        <>
          <section><div className="ui-card-title"><h2>En cours</h2>{running.length > 0 && <Link to="/optimizations/active">Ouvrir le suivi</Link>}</div>
            {running.length > 0 ? <div className="ui-grid-cards">{running.map((s) => <StudyCard key={s.id} study={s} />)}</div>
              : <div className="ui-card"><p className="ui-muted">Aucune optimisation en cours. <Link to="/optimizations/new">En lancer une</Link></p></div>}</section>
          {done.length > 0 && (<section><div className="ui-card-title"><h2>Derniers résultats</h2><Link to="/optimizations/list">Voir toutes mes optimisations</Link></div><div className="ui-grid-cards">{done.slice(0, 3).map((s) => <StudyCard key={s.id} study={s} />)}</div></section>)}
        </>
      )}
    </>
  );
}
