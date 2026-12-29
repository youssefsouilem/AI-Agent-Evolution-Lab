import { useParams, useSearchParams, Link } from 'react-router-dom';
import { SearchX } from 'lucide-react';
import Loader from '../../components/agent-optimization/Loader.jsx';
import EmptyState from '../../components/agent-optimization/EmptyState.jsx';
import usePolling from '../../components/agent-optimization/usePolling.js';
import { getStudy } from '../../services/optimizationApi.js';
import OptimizationTracking from './OptimizationTracking.jsx';
import OptimizationResult from './OptimizationResult.jsx';

// Une seule adresse /optimizations/:id : suivi tant que l'étude travaille, résultat quand elle est terminée.
export default function OptimizationDetail() {
  const { id } = useParams();
  const [sp] = useSearchParams();
  const { data: study, error, loading, reload } = usePolling(() => getStudy(id), { interval: 3000, deps: [id] });
  if (loading && !study) return <Loader />;
  if (error && !study) {
    return <div className="ui-card"><EmptyState icon={SearchX} title="Optimisation introuvable" text="Elle n'existe pas ou a été supprimée."
      action={<Link className="ui-btn ui-btn-primary" to="/optimizations/list">Mes optimisations</Link>} /></div>;
  }
  const showResult = study.status === 'COMPLETED' || (study.status === 'CANCELLED' && sp.get('view') === 'result');
  return showResult ? <OptimizationResult study={study} reload={reload} /> : <OptimizationTracking study={study} reload={reload} />;
}
