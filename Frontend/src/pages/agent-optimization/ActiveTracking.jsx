import { Link, Navigate } from 'react-router-dom';
import { Activity, Plus } from 'lucide-react';
import Loader from '../../components/agent-optimization/Loader.jsx';
import EmptyState from '../../components/agent-optimization/EmptyState.jsx';
import PageHeader from '../../components/agent-optimization/PageHeader.jsx';
import usePolling from '../../components/agent-optimization/usePolling.js';
import { listStudies } from '../../services/optimizationApi.js';

// Entrée du menu « Suivi de l'optimisation » : ouvre l'étude en cours (ou la plus récente en attente).
export default function ActiveTracking() {
  const { data, loading } = usePolling(() => listStudies({ mine: true, size: 100 }));
  if (loading && !data) return <Loader />;
  const live = (data?.content || []).filter((s) => s.status === 'RUNNING' || s.status === 'PENDING').sort((a, b) => (a.status === 'RUNNING' ? -1 : 1) - (b.status === 'RUNNING' ? -1 : 1));
  if (live.length) return <Navigate to={`/optimizations/${live[0].id}`} replace />;
  return (
    <>
      <PageHeader title="Suivi de l'optimisation" subtitle="Suivez en direct l'avancement de votre optimisation." />
      <div className="ui-card"><EmptyState icon={Activity} title="Aucune optimisation en cours" text="Lancez une optimisation pour la suivre ici."
        action={<Link className="ui-btn ui-btn-primary" to="/optimizations/new"><Plus size={18} />Nouvelle optimisation</Link>} /></div>
    </>
  );
}
