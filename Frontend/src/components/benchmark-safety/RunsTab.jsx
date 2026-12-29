import { useState } from 'react'
import StatusChip from '../common/StatusChip'
import { useRole } from '../common/RoleContext'
import { originLabel, versionLabel } from './mockData.js'
import { useM4 } from './M4Provider.jsx'
import { errorLabel, splitLabel } from '../../services/benchmarkApi.js'

const ORIGINS = [['all', 'Toutes'], ['Manuel', 'Manuelles'], ['M5', 'Lancées par M5']]
const FILTERS = [['all', 'Toutes'], ['live', 'En cours'], ['COMPLETED', 'Terminées'], ['ERROR', 'En erreur']]

// Onglet « Manches » : toutes les manches de CE benchmark (remplace les anciennes pages Manches et Historique)
export default function RunsTab({ benchmark: b }) {
  const { runs, retryRun, scoreOf, m1Down, me } = useM4()
  const { isAdmin } = useRole()
  const [filter, setFilter] = useState('all')
  const [origin, setOrigin] = useState('all')
  const mine = runs.filter((r) => r.benchmarkId === b.id && (isAdmin || r.user === me))
  const isLive = (r) => r.status === 'PENDING' || r.status === 'RUNNING'
  const matchStatus = (r, f) => f === 'all' || (f === 'live' ? isLive(r) : r.status === f)
  const matchOrigin = (r) => origin === 'all' || r.origin === origin
  const match = (r) => matchStatus(r, filter) && matchOrigin(r)
  const count = (f) => mine.filter((r) => matchStatus(r, f) && matchOrigin(r)).length
  const countOrigin = (o) => mine.filter((r) => o === 'all' || r.origin === o).length
  const m5 = mine.filter((r) => r.origin === 'M5')
  const study = m5.length ? m5.reduce((a, r) => (r.trial > a.trial ? r : a), m5[0]) : null
  const rows = mine.filter(match)

  return (
    <>
      {study?.studyTotal && (
        <div className="rule" role="status" aria-label="Étude M5">
          <b>Étude M5 #{study.studyId} : essai {study.trial} sur {study.studyTotal}</b>
          <div className="br" style={{ marginTop: 6 }}><i style={{ width: `${(study.trial / study.studyTotal) * 100}%` }} /></div>
          <span className="mu">Entraînement uniquement : les examens finaux restent cachés à M5.</span>
        </div>
      )}
      <div className="ctl" role="group" aria-label="Filtrer par origine">
        <span className="mu">Origine :</span>
        {ORIGINS.map(([key, label]) => (
          <button key={key} className={`pill${origin === key ? ' ex' : ''}`} aria-pressed={origin === key} onClick={() => setOrigin(key)}>
            {label} ({countOrigin(key)})
          </button>
        ))}
      </div>
      <div className="ctl" role="group" aria-label="Filtrer les manches">
        <span className="mu">Afficher :</span>
        {FILTERS.map(([key, label]) => (
          <button key={key} className={`pill${filter === key ? ' ex' : ''}`} aria-pressed={filter === key} onClick={() => setFilter(key)}>
            {label} ({count(key)})
          </button>
        ))}
      </div>
      <div className="cd" style={{ overflowX: 'auto' }}>
        <table>
          <thead><tr><th>Manche</th><th>Version</th><th>Jeu</th><th>Origine</th><th>Statut</th><th>Score</th><th></th></tr></thead>
          <tbody>
            {rows.length ? rows.map((r) => (
              <tr key={r.id}>
                <td><b>#{r.id}</b><br /><span className="mu">{r.date}</span></td>
                <td>{versionLabel(r.versionId)}</td>
                <td>{splitLabel(r.split)}</td>
                <td><span className={`og${r.origin === 'M5' ? ' m5' : ''}`}>{originLabel(r)}</span></td>
                <td>
                  <StatusChip status={r.status} />
                  {isLive(r) && <> <span className="mu">{r.progress}/{r.total}</span></>}
                  {r.status === 'ERROR' && r.errorCode && <><br /><span className="mu">{errorLabel(r.errorCode)} ({r.errorCode})</span></>}
                </td>
                <td>{r.status === 'COMPLETED' ? <b style={{ color: 'var(--st)' }}>{scoreOf(r)} <span className="mu">/ 100</span></b> : <span className="mu">{r.status === 'ERROR' ? 'non noté' : 'en cours'}</span>}</td>
                <td style={{ whiteSpace: 'nowrap' }}>
                  {r.status === 'ERROR' && (r.retriedBy
                    ? <span className="mu">Relancée (#{r.retriedBy})</span>
                    : <button className="bt sm" disabled={m1Down} title={m1Down ? 'M1 est injoignable' : undefined} onClick={() => retryRun(r)}>▷ Relancer</button>)}
                </td>
              </tr>
            )) : <tr><td colSpan="7" className="mu">Aucune manche pour ce filtre.</td></tr>}
          </tbody>
        </table>
      </div>
      <p className="mu">ERROR = échec technique (M1 en panne ou trop lent). Une manche en ERROR n’est jamais comptée comme réussie, et « Relancer » garde l’ancienne ligne.</p>
    </>
  )
}
