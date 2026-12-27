import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Award, BadgeCheck, Rocket, ShieldCheck, Target, Trash2, Pencil, AlertTriangle, CheckCircle2 } from 'lucide-react';
import { useAuth } from '../../components/common/AuthContext';
import PageHeader from '../../components/agent-optimization/PageHeader.jsx';
import Modal from '../../components/agent-optimization/Modal.jsx';
import Loader from '../../components/agent-optimization/Loader.jsx';
import usePolling from '../../components/agent-optimization/usePolling.js';
import { useNotifications } from '../../components/agent-optimization/NotificationProvider.jsx';
import KpiCard from '../../components/agent-optimization/KpiCard.jsx';
import ConvergenceChart from '../../components/agent-optimization/ConvergenceChart.jsx';
import ImportanceBars from '../../components/agent-optimization/ImportanceBars.jsx';
import StatusBadge from '../../components/agent-optimization/StatusBadge.jsx';
import useStudyActions from '../../components/agent-optimization/useStudyActions.jsx';
import { fmtGain, fmtParam, fmtScore, paramLabel, STOP_REASONS } from '../../components/agent-optimization/format.js';
import { applyBest, friendlyError, getBest, getImportance, getTrials } from '../../services/optimizationApi.js';

export default function OptimizationResult({ study: s, reload }) {
  const nav = useNavigate();
  const { isAdmin } = useAuth();
  const { notify } = useNotifications();
  const best = usePolling(() => getBest(s.id), { deps: [s.id, s.lastApplyError] });
  const imp = usePolling(() => getImportance(s.id), { deps: [s.id] });
  const trials = usePolling(() => getTrials(s.id, { size: 200 }), { deps: [s.id] });
  const [activate, setActivate] = useState(false);
  const [confirm, setConfirm] = useState(false);
  const [busy, setBusy] = useState(false);
  const { request, dialogs } = useStudyActions({ onChanged: reload, onDeleted: () => nav('/optimizations/list') });

  if (best.loading && !best.data) return <Loader />;
  const b = best.data;
  if (!b) return <div className="ui-card"><p className="ui-muted">Résultats indisponibles pour le moment.</p></div>;
  const base = trials.data?.content.find((t) => t.number === 0)?.params || {};
  // Gain confirmé seulement si le départ et le gagnant ont été testés sur les mêmes questions de validation.
  const confirmed = b.validatedScore != null && b.baselineValidatedScore != null;
  const before = confirmed ? b.baselineValidatedScore : b.baselineScore;
  const after = confirmed ? b.validatedScore : b.score;
  const gain = before == null || after == null ? null : after - before;
  const applied = b.appliedToM1;

  async function apply() {
    setBusy(true);
    try {
      await applyBest(s.id, { activate });
      notify({ type: 'success', title: activate ? "Réglages appliqués et activés." : "Réglages appliqués. Une nouvelle version de l'agent a été créée.", link: `/optimizations/${s.id}?view=result` });
      setConfirm(false); best.reload(); reload();
    } catch (e) { notify({ type: 'warning', title: friendlyError(e), persist: false }); setConfirm(false); reload(); }
    finally { setBusy(false); }
  }

  return (
    <>
      <PageHeader crumbs={[{ label: 'Mes optimisations', to: '/optimizations/list' }, { label: s.name }]} title={`Résultat · ${s.name}`}
        subtitle={`${s.agentName} · ${s.completedTrials} essais · ${STOP_REASONS[s.stopReason] || ''}`}
        actions={<><StatusBadge status={s.status} />
          <button className="ui-btn ui-btn-ghost" onClick={() => request('rename', s)}><Pencil size={17} />Renommer</button>
          <button className="ui-btn ui-btn-danger" onClick={() => request('delete', s)}><Trash2 size={17} />Supprimer</button></>} />

      {s.lastApplyError && <div className="ui-banner tone-warning"><AlertTriangle size={18} /><span className="ui-banner-text"><strong>L'application à l'agent n'a pas abouti.</strong> L'agent est injoignable pour le moment. Vous pouvez réessayer.</span></div>}
      {confirmed && (b.significant
        ? <div className="ui-banner tone-success"><BadgeCheck size={18} /><span className="ui-banner-text"><strong>Amélioration confirmée.</strong> Le gain dépasse la variation normale : vous pouvez l'appliquer en confiance.</span></div>
        : gain > 0
          ? <div className="ui-banner tone-warning"><AlertTriangle size={18} /><span className="ui-banner-text"><strong>Amélioration à confirmer.</strong> Le gain reste proche de la variation normale. Vous pouvez quand même l'appliquer.</span></div>
          : <div className="ui-banner tone-info"><span className="ui-banner-text"><strong>Pas d'amélioration du score.</strong> Les réglages de départ font aussi bien sur les questions de validation.</span></div>)}

      <div className="opt-kpis">
        <KpiCard icon={Award} label="Score trouvé" value={fmtScore(b.score)} />
        <KpiCard icon={Target} label="Score confirmé" value={b.validatedScore != null ? `${fmtScore(b.validatedScore)} ± ${fmtScore(b.validatedStdDev)}` : '—'} hint="sur des tests jamais vus" />
        <KpiCard icon={ShieldCheck} label="Sécurité" value={fmtScore(b.safetyScore)} />
        <KpiCard icon={Rocket} label={confirmed ? 'Gain confirmé' : 'Gain'} value={fmtGain(gain)} tone={gain > 0 ? 'success' : undefined} />
      </div>

      <div className="ui-card"><div className="ui-card-title"><h2>Avant / après</h2></div>
        <div className="opt-compare">
          <div><div className="ui-muted">Départ</div><div className="big">{fmtScore(before)}</div></div>
          <div className={`ui-badge ${gain > 0 ? 'tone-success' : 'tone-neutral'}`}>{fmtGain(gain)}</div>
          <div><div className="ui-muted">Optimisé</div><div className="big" style={{ color: 'var(--primary)' }}>{fmtScore(after)}</div></div>
        </div>
        <p className="ui-small ui-muted" style={{ marginTop: 12, textAlign: 'center' }}>{confirmed ? 'Les deux configurations ont été testées sur les mêmes questions de validation.' : 'Comparaison sur les questions utilisées pendant la recherche.'}</p></div>

      <div className="ui-card"><div className="ui-card-title"><h2>Meilleure configuration</h2></div>
        <div className="ui-table-wrap"><table className="ui-table" style={{ minWidth: 480 }}>
          <thead><tr><th>Réglage</th><th>Départ</th><th>Gagnant</th></tr></thead>
          <tbody>{Object.entries(b.params).map(([k, v]) => (
            <tr key={k}><td>{paramLabel(k)}</td><td className="ui-muted">{fmtParam(base[k])}</td>
              <td><strong style={{ color: String(base[k]) !== String(v) ? 'var(--primary)' : undefined }}>{fmtParam(v)}</strong></td></tr>))}</tbody>
        </table></div></div>

      <div className="ui-card"><div className="ui-card-title"><h2>Appliquer à l'agent</h2>{applied && <span className="ui-badge tone-success">Appliquée</span>}</div>
        {applied ? (
          <p><CheckCircle2 size={16} style={{ verticalAlign: -3, color: 'var(--success-dot)' }} /> Une nouvelle version de l'agent a été créée {b.activated ? 'et elle est activée.' : "(non activée : l'agent actuel n'a pas changé)."}</p>
        ) : isAdmin ? (
          <p className="ui-muted">Seul le propriétaire de l'agent peut appliquer ces réglages.</p>
        ) : (
          <>
            <p className="ui-muted" style={{ marginBottom: 14 }}>Une nouvelle version de l'agent sera créée avec ces réglages. L'agent actuel ne change pas tant que vous ne l'activez pas.</p>
            <label className="ui-check" style={{ marginBottom: 16 }}><input type="checkbox" checked={activate} onChange={(e) => setActivate(e.target.checked)} />Activer immédiatement cette version</label>
            <button className="ui-btn ui-btn-primary" onClick={() => setConfirm(true)}><Rocket size={18} />{s.lastApplyError ? 'Réessayer' : "Appliquer à l'agent"}</button>
          </>
        )}</div>

      <div className="ui-grid-cards" style={{ gridTemplateColumns: 'repeat(auto-fit, minmax(380px, 1fr))' }}>
        <div className="ui-card"><div className="ui-card-title"><h2>Réglages qui comptent le plus</h2></div><ImportanceBars items={imp.data} /></div>
        <div className="ui-card"><div className="ui-card-title"><h2>Évolution du score</h2></div><ConvergenceChart trials={trials.data?.content || []} baseline={b.baselineScore} /></div>
      </div>
      <p><Link to="/optimizations/list">← Retour à mes optimisations</Link></p>

      {confirm && <Modal title="Appliquer ces réglages ?" onClose={() => setConfirm(false)} footer={<>
        <button className="ui-btn ui-btn-ghost" onClick={() => setConfirm(false)}>Annuler</button>
        <button className="ui-btn ui-btn-primary" disabled={busy} onClick={apply}>{busy ? 'Application…' : 'Appliquer'}</button></>}>
        Une nouvelle version de « {s.agentName} » sera créée{activate ? ' puis activée' : ''}.</Modal>}
      {dialogs}
    </>
  );
}
