import { fmtScore } from './format.js';

export default function AutoStopCard({ study }) {
  const c = study.convergence;
  if (!c || study.earlyStop.mode === 'OFF') return null;
  const auto = c.mode === 'AUTO';
  const pct = auto ? Math.min(100, Math.round((c.noise / Math.max(c.improvementRoom, 0.1)) * 100)) : 0;
  return (
    <div className="ui-card">
      <div className="ui-card-title"><h2>Arrêt automatique</h2><span className="ui-badge tone-info">{auto ? 'Activé' : 'Patience'}</span></div>
      {auto ? (
        <>
          <p className="ui-muted" style={{ marginBottom: 12 }}>
            L'optimisation s'arrête quand le progrès encore possible devient plus petit que la variation normale des résultats.
          </p>
          <div className="opt-two">
            <div><div className="ui-small ui-muted">Progrès encore possible</div><strong style={{ fontSize: 22 }}>≈ {fmtScore(c.improvementRoom)} pts</strong></div>
            <div><div className="ui-small ui-muted">Variation normale</div><strong style={{ fontSize: 22 }}>≈ {fmtScore(c.noise)} pts</strong></div>
          </div>
          <div style={{ marginTop: 14 }}><div className={`ui-bar ${pct >= 100 ? 'tone-success-bar' : ''}`}><span style={{ width: `${Math.min(100, pct)}%` }} /></div></div>
          <p className="ui-small ui-muted" style={{ marginTop: 8 }}>Minimum de {c.minTrials} essais avant de pouvoir s'arrêter.</p>
        </>
      ) : (
        <p className="ui-muted">Arrêt si aucun progrès pendant {study.earlyStop.patience || 8} essais d'affilée.</p>
      )}
    </div>
  );
}
