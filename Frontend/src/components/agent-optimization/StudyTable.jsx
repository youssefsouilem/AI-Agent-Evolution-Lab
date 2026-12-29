import { Link } from 'react-router-dom';
import { Square, RotateCcw, Trash2, Eye, Trophy } from 'lucide-react';
import StatusBadge from './StatusBadge.jsx';
import ProgressBar, { barTone } from './ProgressBar.jsx';
import RowMenu from './RowMenu.jsx';
import { canDo, fmtDate, fmtScore, progressOf } from './format.js';

// Action rapide selon le statut (bouton visible dans la ligne).
function quick(s, admin) {
  if (s.status === 'RUNNING' || s.status === 'PENDING') return { action: 'cancel', label: 'Arrêter', icon: Square, cls: 'ui-btn-danger' };
  if (s.status === 'FAILED' && admin) return { action: 'view', label: 'Voir', icon: Eye, cls: 'ui-btn-ghost' };
  if (s.status === 'FAILED') return { action: 'restart', label: 'Relancer', icon: RotateCcw, cls: 'ui-btn-primary' };
  if (s.status === 'COMPLETED') return { action: 'result', label: 'Résultat', icon: Trophy, cls: 'ui-btn-ghost' };
  if (s.status === 'CANCELLED') return { action: 'delete', label: 'Supprimer', icon: Trash2, cls: 'ui-btn-danger' };
  return null;
}

export default function StudyTable({ studies, onAction, admin = false }) {
  return (
    <div className="ui-table-wrap">
      <table className="ui-table">
        <thead><tr>
          <th>Étude</th>{admin && <th>Propriétaire</th>}<th>Agent</th><th>Statut</th><th>Progression</th><th>Meilleur score</th><th>Créée</th><th style={{ textAlign: 'right' }}>Actions</th>
        </tr></thead>
        <tbody>
          {studies.map((s) => {
            const q = quick(s, admin);
            const p = progressOf(s);
            return (
              <tr key={s.id}>
                <td><Link to={`/optimizations/${s.id}`} style={{ fontWeight: 700, color: 'var(--text)' }}>{s.name}</Link>
                  {s.lastApplyError && <div className="ui-small" style={{ color: 'var(--warning)' }}>Application à l'agent à refaire</div>}</td>
                {admin && <td>{s.ownerName}</td>}
                <td>{s.agentName}</td>
                <td><StatusBadge status={s.status} /></td>
                <td style={{ minWidth: 150 }}>
                  <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
                    <ProgressBar value={p} tone={barTone(s.status)} /><span className="ui-small ui-muted">{s.completedTrials}/{s.maxTrials}</span>
                  </div>
                </td>
                <td><strong>{fmtScore(s.bestScore)}</strong></td>
                <td className="ui-small ui-muted">{fmtDate(s.createdAt)}</td>
                <td>
                  <div style={{ display: 'flex', gap: 6, justifyContent: 'flex-end', alignItems: 'center' }}>
                    {q && <button className={`ui-btn ui-btn-sm ${q.cls}`} onClick={() => onAction(q.action, s)}><q.icon size={15} />{q.label}</button>}
                    <RowMenu study={s} onAction={onAction} isAllowed={(action, status) => canDo(action, status) && !(admin && action === 'restart')} />
                  </div>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
