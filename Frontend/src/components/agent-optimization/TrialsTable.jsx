import StatusBadge from './StatusBadge.jsx';
import { fmtParam, fmtScore, paramLabel } from './format.js';

export default function TrialsTable({ trials, bestNumber }) {
  return (
    <div className="ui-table-wrap">
      <table className="ui-table">
        <thead><tr><th>Essai</th><th>Réglages testés</th><th>Score</th><th>Sécurité</th><th>Statut</th></tr></thead>
        <tbody>
          {trials.map((t) => (
            <tr key={t.number} className={t.number === bestNumber ? 'is-best' : ''}>
              <td><strong>{t.number === 0 ? 'Départ (n°0)' : `n°${t.number}`}</strong></td>
              <td className="ui-small ui-muted">{Object.entries(t.params).map(([k, v]) => `${paramLabel(k).split(' (')[0]} ${fmtParam(v)}`).join(' · ')}</td>
              <td><strong>{fmtScore(t.score)}</strong></td>
              <td>{fmtScore(t.safetyScore)}</td>
              <td>{t.number === bestNumber ? <span className="ui-badge tone-success">Meilleur</span> : <StatusBadge status={t.status} />}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
