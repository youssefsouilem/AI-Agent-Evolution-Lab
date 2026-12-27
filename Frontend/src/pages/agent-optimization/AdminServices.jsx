import { AlertTriangle, ExternalLink, RefreshCw } from 'lucide-react';
import PageHeader from '../../components/agent-optimization/PageHeader.jsx';
import Loader from '../../components/agent-optimization/Loader.jsx';
import usePolling from '../../components/agent-optimization/usePolling.js';
import { getHealth } from '../../services/optimizationApi.js';

const IF_DOWN = {
  M5: "Plus aucune optimisation ne peut être créée, suivie ou appliquée. Les autres modules ne sont pas touchés.",
  ENGINE: "Les optimisations en cours s'arrêtent et passent en échec. Elles pourront être reprises au retour du moteur.",
  M4: "Les optimisations en cours sont mises en pause, puis passent en échec si le service ne revient pas.",
  M1: "Impossible de charger les agents ou d'appliquer un résultat. Les optimisations en cours continuent.",
  M7: "Les événements sont gardés en attente et envoyés dès le retour du service. Rien n'est perdu.",
  DB: "Plus aucune optimisation ne peut être créée ni suivie.",
  MLFLOW: "Aucun impact pour les utilisateurs : seul l'historique détaillé est temporairement indisponible.",
};
const TONE = { UP: ['tone-success', 'Opérationnel'], DEGRADED: ['tone-warning', 'Dégradé'], DOWN: ['tone-danger', 'Indisponible'] };
const MLFLOW = import.meta.env.VITE_MLFLOW_URL || 'http://localhost:5000';

export default function AdminServices() {
  const { data, error, reload } = usePolling(getHealth, { interval: 10000 });
  if (!data && !error) return <Loader />;
  // M5 lui-même ne répond plus : on ne peut plus lire l'état des autres services.
  if (error) {
    return (
      <>
        <PageHeader title="Services" subtitle="État des services dont dépend l'optimisation." actions={<button className="ui-btn ui-btn-ghost" onClick={reload}><RefreshCw size={17} />Réessayer</button>} />
        <div className="ui-banner tone-danger"><AlertTriangle size={18} /><span className="ui-banner-text"><strong>Le service d'optimisation (M5) ne répond pas.</strong> L'état des autres services est inconnu tant qu'il est en panne.</span></div>
        <div className="ui-card">
          <div className="ui-card-title" style={{ marginBottom: 8 }}><h2 style={{ fontSize: 16 }}>Service d'optimisation (M5)</h2><span className="ui-badge tone-danger">Indisponible</span></div>
          <p className="ui-small"><strong>Conséquences :</strong> {IF_DOWN.M5}</p>
        </div>
      </>
    );
  }
  const c = data.capacity; const l = data.limits;
  return (
    <>
      <PageHeader title="Services" subtitle="État des services dont dépend l'optimisation."
        actions={<button className="ui-btn ui-btn-ghost" onClick={reload}><RefreshCw size={17} />Actualiser</button>} />
      <div className="ui-grid-cards">
        {data.services.map((s) => (
          <div className="ui-card" key={s.key}>
            <div className="ui-card-title" style={{ marginBottom: 8 }}><h2 style={{ fontSize: 16 }}>{s.name}</h2><span className={`ui-badge ${TONE[s.status][0]}`}>{TONE[s.status][1]}</span></div>
            <p className="ui-muted">{s.detail}</p>
            <p className="ui-small" style={{ marginTop: 12 }}><strong>Si ce service tombe :</strong> {IF_DOWN[s.key]}</p>
            {s.key === 'MLFLOW' && <a className="ui-btn ui-btn-ghost ui-btn-sm" style={{ marginTop: 14 }} href={MLFLOW} target="_blank" rel="noreferrer"><ExternalLink size={16} />Ouvrir MLflow (nouvel onglet)</a>}
          </div>
        ))}
      </div>
      <div className="ui-card"><div className="ui-card-title"><h2>Capacité et limites</h2></div>
        <div className="opt-kpis">
          <div className="opt-recap-row" style={{ flexDirection: 'column' }}><span className="ui-muted">Optimisations en cours</span><strong style={{ fontSize: 22 }}>{c.running} / {c.max}</strong></div>
          <div className="opt-recap-row" style={{ flexDirection: 'column' }}><span className="ui-muted">En attente</span><strong style={{ fontSize: 22 }}>{c.pending}</strong></div>
          <div className="opt-recap-row" style={{ flexDirection: 'column' }}><span className="ui-muted">Par agent et par utilisateur</span><strong style={{ fontSize: 22 }}>{l.activePerAgent} active</strong></div>
          <div className="opt-recap-row" style={{ flexDirection: 'column' }}><span className="ui-muted">Essais par étude</span><strong style={{ fontSize: 22 }}>{l.minTrials} à {l.maxTrials}</strong></div>
        </div></div>
    </>
  );
}
