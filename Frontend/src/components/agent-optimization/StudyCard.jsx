import { Link } from 'react-router-dom';
import StatusBadge from './StatusBadge.jsx';
import ProgressBar, { barTone } from './ProgressBar.jsx';
import { fmtGain, fmtScore, gainOf, progressOf } from './format.js';

export default function StudyCard({ study: s }) {
  const g = gainOf(s);
  return (
    <Link to={`/optimizations/${s.id}`} className="opt-card" style={{ textDecoration: 'none' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8, alignItems: 'flex-start' }}>
        <div><div style={{ fontWeight: 800, fontSize: 16, color: 'var(--text)' }}>{s.name}</div><div className="ui-small ui-muted">{s.agentName}</div></div>
        <StatusBadge status={s.status} />
      </div>
      {s.status === 'RUNNING' || s.status === 'PENDING' ? (
        <>
          <ProgressBar value={progressOf(s)} tone={barTone(s.status)} />
          <div className="ui-small ui-muted">{s.status === 'PENDING' ? "En attente de démarrage" : `Essai ${s.completedTrials} sur ${s.maxTrials} · meilleur score ${fmtScore(s.bestScore)}`}</div>
        </>
      ) : (
        <div className="opt-two">
          <div><div className="ui-small ui-muted">Meilleur score</div><strong style={{ fontSize: 22, color: 'var(--text)' }}>{fmtScore(s.bestScore)}</strong></div>
          <div><div className="ui-small ui-muted">Gain</div><strong style={{ fontSize: 22, color: g > 0 ? 'var(--success)' : 'var(--text)' }}>{fmtGain(g)}</strong></div>
        </div>
      )}
    </Link>
  );
}
