import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Plus, Search, ListChecks } from 'lucide-react';
import PageHeader from '../../components/agent-optimization/PageHeader.jsx';
import Loader from '../../components/agent-optimization/Loader.jsx';
import EmptyState from '../../components/agent-optimization/EmptyState.jsx';
import usePolling from '../../components/agent-optimization/usePolling.js';
import { useAuth } from '../../components/common/AuthContext';
import StudyTable from '../../components/agent-optimization/StudyTable.jsx';
import useStudyActions from '../../components/agent-optimization/useStudyActions.jsx';
import { STATUS, STATUS_FILTERS } from '../../components/agent-optimization/format.js';
import { listStudies } from '../../services/optimizationApi.js';

const SIZE = 10;
export default function MyOptimizations() {
  const { user } = useAuth();
  const [q, setQ] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading, reload } = usePolling(() => listStudies({ mine: true, q, status, page, size: SIZE }), { interval: 5000, deps: [q, status, page, user.id] });
  const { request, dialogs } = useStudyActions({ onChanged: reload });
  const rows = data?.content || [];
  const total = data?.totalElements || 0;
  const pages = Math.max(1, Math.ceil(total / SIZE));

  return (
    <>
      <PageHeader title="Mes optimisations" subtitle="Toutes vos études, avec leur avancement et leur meilleur score."
        actions={<Link className="ui-btn ui-btn-primary" to="/optimizations/new"><Plus size={18} />Nouvelle optimisation</Link>} />
      <div className="ui-card">
        <div className="opt-toolbar">
          <div className="opt-search"><Search size={18} /><input className="ui-input" placeholder="Rechercher une étude ou un agent" aria-label="Rechercher" value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} /></div>
          <div className="opt-chipbar">
            <button className={`opt-chip ${status === '' ? 'sel' : ''}`} onClick={() => { setStatus(''); setPage(0); }}>Toutes</button>
            {STATUS_FILTERS.map((s) => <button key={s} className={`opt-chip ${status === s ? 'sel' : ''}`} onClick={() => { setStatus(s); setPage(0); }}>{STATUS[s].label}</button>)}
          </div>
        </div>
        {loading && !data ? <Loader /> : rows.length === 0 ? (
          <EmptyState icon={ListChecks} title="Aucune étude trouvée" text={q || status ? 'Essayez un autre filtre.' : "Vous n'avez pas encore lancé d'optimisation."} />
        ) : (
          <>
            <StudyTable studies={rows} onAction={request} />
            <div className="ui-pagination">
              <span>{total} étude{total > 1 ? 's' : ''}</span>
              <div className="ui-pagination-actions">
                <button className="ui-btn ui-btn-ghost ui-btn-sm" disabled={page === 0} onClick={() => setPage(page - 1)}>Précédent</button>
                <span>Page {page + 1} / {pages}</span>
                <button className="ui-btn ui-btn-ghost ui-btn-sm" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>Suivant</button>
              </div>
            </div>
          </>
        )}
      </div>
      {dialogs}
    </>
  );
}
