import { Link, useNavigate } from 'react-router-dom';
import { Activity, Gauge, ShieldCheck, TrendingUp, Pencil, Square, RotateCcw, Trash2, Trophy } from 'lucide-react';
import { useAuth } from '../../components/common/AuthContext';
import PageHeader from '../../components/agent-optimization/PageHeader.jsx';
import usePolling from '../../components/agent-optimization/usePolling.js';
import KpiCard from '../../components/agent-optimization/KpiCard.jsx';
import ProgressBar, { barTone } from '../../components/agent-optimization/ProgressBar.jsx';
import StatusBadge from '../../components/agent-optimization/StatusBadge.jsx';
import AutoStopCard from '../../components/agent-optimization/AutoStopCard.jsx';
import ConvergenceChart from '../../components/agent-optimization/ConvergenceChart.jsx';
import TrialsTable from '../../components/agent-optimization/TrialsTable.jsx';
import NotifyToggle from '../../components/agent-optimization/NotifyToggle.jsx';
import useStudyActions from '../../components/agent-optimization/useStudyActions.jsx';
import { canDo, failureText, fmtDate, fmtGain, fmtScore, gainOf, progressOf, STOP_REASONS } from '../../components/agent-optimization/format.js';
import { getTrials } from '../../services/optimizationApi.js';

export default function OptimizationTracking({ study: s, reload }) {
  const nav = useNavigate();
  const { isAdmin } = useAuth();
  const live = s.status === 'RUNNING' || s.status === 'PENDING';
  const { data } = usePolling(() => getTrials(s.id, { size: 200 }), { interval: live ? 3000 : 0, deps: [s.id, s.completedTrials, s.status] });
  const trials = data?.content || [];
  const { request, dialogs } = useStudyActions({ onChanged: reload, onDeleted: () => nav('/optimizations/list') });
  const g = gainOf(s);
  const safety = s.bestSafetyScore;

  return (
    <>
      <PageHeader crumbs={[{ label: 'Mes optimisations', to: '/optimizations/list' }, { label: s.name }]}
        title={s.name} subtitle={`${s.agentName} · ${s.benchmarkName} · créée ${fmtDate(s.createdAt)}`}
        actions={<>
          <StatusBadge status={s.status} />
          {live && <NotifyToggle studyId={s.id} />}
          <button className="ui-btn ui-btn-ghost" onClick={() => request('rename', s)}><Pencil size={17} />Renommer</button>
          {canDo('edit', s.status) && !isAdmin && <Link className="ui-btn ui-btn-ghost" to={`/optimizations/${s.id}/edit`}>Modifier</Link>}
          {live && <button className="ui-btn ui-btn-danger" onClick={() => request('cancel', s)}><Square size={17} />Arrêter et garder les résultats</button>}
          {s.status === 'FAILED' && !isAdmin && <button className="ui-btn ui-btn-primary" onClick={() => request('restart', s)}><RotateCcw size={17} />Relancer</button>}
          {s.status === 'CANCELLED' && <Link className="ui-btn ui-btn-primary" to={`/optimizations/${s.id}?view=result`}><Trophy size={17} />Voir le résultat</Link>}
          {!live && <button className="ui-btn ui-btn-danger" onClick={() => request('delete', s)}><Trash2 size={17} />Supprimer</button>}
        </>} />

      {s.status === 'FAILED' && <div className="ui-banner tone-danger"><span className="ui-banner-text"><strong>Optimisation en échec.</strong> {failureText(s.failureReason)} Vos essais déjà réalisés sont conservés.</span>
        {!isAdmin && <button className="ui-btn ui-btn-sm ui-btn-primary" onClick={() => request('restart', s)}>Relancer</button>}</div>}
      {s.status === 'CANCELLED' && <div className="ui-banner tone-warning"><span className="ui-banner-text">{STOP_REASONS.CANCELLED}</span></div>}
      {s.status === 'PENDING' && <div className="ui-banner tone-info"><span className="ui-banner-text">En attente d'une place libre. Elle démarrera automatiquement.</span></div>}

      {s.status === 'RUNNING' && s.phase === 'VALIDATION' && <div className="ui-banner tone-info"><span className="ui-banner-text"><strong>Vérification finale.</strong> La meilleure configuration et celle de départ sont testées sur des questions jamais vues.</span></div>}

      <div className="opt-kpis">
        <KpiCard icon={Activity} label="Progression" value={`${s.completedTrials}/${s.maxTrials}`} hint="essais réalisés" />
        <KpiCard icon={Gauge} label="Meilleur score" value={fmtScore(s.bestScore)} hint={s.baselineScore != null ? `départ : ${fmtScore(s.baselineScore)}` : ''} />
        <KpiCard icon={TrendingUp} label="Gain vs départ" value={fmtGain(g)} />
        <KpiCard icon={ShieldCheck} label="Sécurité" value={fmtScore(safety)} hint={`minimum ${s.minSafetyScore}`} />
      </div>

      <div className="ui-card"><div className="ui-card-title"><h2>Avancement</h2><span className="ui-muted">{progressOf(s)} %</span></div>
        <ProgressBar value={progressOf(s)} tone={barTone(s.status)} /></div>

      {live && <AutoStopCard study={s} />}

      <div className="ui-card"><div className="ui-card-title"><h2>Évolution du score</h2></div><ConvergenceChart trials={trials} baseline={s.baselineScore} /></div>
      <div className="ui-card"><div className="ui-card-title"><h2>Essais</h2><span className="ui-small ui-muted">{trials.length} au total</span></div>
        {trials.length ? <TrialsTable trials={trials} bestNumber={s.bestTrialNumber} /> : <p className="ui-muted">Les essais apparaîtront ici dès le démarrage.</p>}</div>
      {dialogs}
    </>
  );
}
