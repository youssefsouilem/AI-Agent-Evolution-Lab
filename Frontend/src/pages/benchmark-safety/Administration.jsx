import { useState } from 'react'
import { Navigate } from 'react-router-dom'
import PageHead from '../../components/common/PageHead'
import StatusChip from '../../components/common/StatusChip'
import { useRole } from '../../components/common/RoleContext'
import { originLabel, versionLabel } from '../../components/benchmark-safety/mockData'
import { errorLabel, splitLabel } from '../../services/benchmarkApi'
import { finalExamCount, requiredExams, useM4 } from '../../components/benchmark-safety/M4Provider'

const LABEL = { VALIDATE: 'Valider le benchmark (scores officiels)', DELETE: 'Supprimer le benchmark (définitif)' }
const RESULT = { ACCEPTED: 'Acceptée', REFUSED: 'Refusée' }

// Écran réservé à l'administrateur : accepter ou refuser les demandes
export default function Administration() {
  const { isAdmin } = useRole()
  const { requests, benchmarks, decide, runs, deleteRun, scoreOf } = useM4()
  const [reason, setReason] = useState('')
  const [confirmId, setConfirmId] = useState(null)
  if (!isAdmin) return <Navigate to="/benchmark-safety/accueil" replace />

  const pending = requests.filter((r) => r.status === 'PENDING')
  const done = requests.filter((r) => r.status !== 'PENDING')
  const bench = (id) => benchmarks.find((b) => b.id === id)

  return (
    <>
      <PageHead title="Administration" subtitle="Les choix sensibles de M4 attendent l’autorisation d’un administrateur." />
      <div className="cd">
        <b className="t">Ce qui demande une autorisation</b>
        <p className="mu" style={{ marginTop: 6 }}><b>Valider un benchmark</b> : ses scores deviennent officiels. Il faut au moins 25 % de défis d’examen final. Une fois validé, il est verrouillé.</p>
        <p className="mu"><b>Supprimer un benchmark</b> : action définitive.</p>
      </div>
      <div className="cd">
        <b className="t">Demandes ({pending.length} en attente)</b>
        <div className="ctl" style={{ marginTop: 8 }}>
          <input placeholder="Motif du refus (facultatif)" value={reason} onChange={(e) => setReason(e.target.value)} style={{ width: 320 }} aria-label="Motif du refus" />
        </div>
        <div style={{ overflowX: 'auto' }}>
          <table>
            <thead><tr><th>Demande</th><th>Benchmark</th><th>Par</th><th>Date</th><th>Décision</th></tr></thead>
            <tbody>
              {pending.length ? pending.map((r) => {
                const b = bench(r.benchmarkId)
                const need = b ? requiredExams(b.challenges.length) : 1
                const blocked = r.type === 'VALIDATE' && (!b || finalExamCount(b) < need)
                return (
                  <tr key={r.id}>
                    <td>{LABEL[r.type]}</td>
                    <td><b>{b?.name || '—'}</b>
                      {r.type === 'VALIDATE' && b && <><br /><span className="mu" style={blocked ? { color: '#b91c1c' } : undefined}>Examens finaux : {finalExamCount(b)} sur {need} requis (25 %){blocked ? ' · validation impossible' : ''}</span></>}
                    </td>
                    <td>{r.by}</td><td>{r.date}</td>
                    <td style={{ whiteSpace: 'nowrap' }}>
                      <button className="pr" style={{ padding: '5px 12px' }} disabled={blocked} title={blocked ? 'Pas assez de défis d’examen final' : undefined} onClick={() => decide(r.id, true)}>Accepter</button>{' '}
                      <button className="bt sm" onClick={() => { decide(r.id, false, reason.trim()); setReason('') }}>Refuser</button>
                    </td>
                  </tr>
                )
              }) : <tr><td colSpan="5" className="mu">Aucune demande en attente.</td></tr>}
            </tbody>
          </table>
        </div>
      </div>
      <div className="cd">
        <b className="t">Toutes les manches ({runs.length})</b>
        <p className="mu" style={{ marginTop: 4 }}>Vue globale de tous les benchmarks, avec l’origine de chaque manche (manuelle ou lancée par M5).</p>
        <div style={{ overflowX: 'auto' }}>
          <table>
            <thead><tr><th>Manche</th><th>Propriétaire</th><th>Benchmark</th><th>Version</th><th>Jeu</th><th>Origine</th><th>Statut</th><th>Score</th><th></th></tr></thead>
            <tbody>
              {runs.length ? runs.map((r) => (
                <tr key={r.id}>
                  <td><b>#{r.id}</b><br /><span className="mu">{r.date}</span></td>
                  <td>{r.user || '—'}</td>
                  <td>{bench(r.benchmarkId)?.name || '—'}</td>
                  <td>{versionLabel(r.versionId)}</td>
                  <td>{splitLabel(r.split)}</td>
                  <td><span className={`og${r.origin === 'M5' ? ' m5' : ''}`}>{originLabel(r)}</span></td>
                  <td><StatusChip status={r.status} />{r.status === 'ERROR' && r.errorCode && <><br /><span className="mu">{errorLabel(r.errorCode)} ({r.errorCode})</span></>}</td>
                  <td>{r.status === 'COMPLETED' ? <b>{scoreOf(r)}</b> : <span className="mu">—</span>}</td>
                  <td style={{ whiteSpace: 'nowrap' }}>
                    {confirmId === r.id ? (
                      <span role="alert"><b style={{ color: '#b91c1c' }}>Supprimer ?</b>{' '}
                        <button className="bt sm" style={{ color: '#b91c1c' }} onClick={() => { deleteRun(r.id); setConfirmId(null) }}>Oui, supprimer</button>{' '}
                        <button className="bt sm" onClick={() => setConfirmId(null)}>Annuler</button></span>
                    ) : <button className="bt sm" disabled={r.status === 'RUNNING' || r.status === 'PENDING'} onClick={() => setConfirmId(r.id)}>Supprimer</button>}
                  </td>
                </tr>
              )) : <tr><td colSpan="9" className="mu">Aucune manche.</td></tr>}
            </tbody>
          </table>
        </div>
      </div>
      {done.length > 0 && (
        <div className="cd">
          <b className="t">Décisions récentes</b>
          <div style={{ overflowX: 'auto' }}>
            <table>
              <thead><tr><th>Demande</th><th>Benchmark</th><th>Par</th><th>Résultat</th></tr></thead>
              <tbody>
                {done.map((r) => (
                  <tr key={r.id}>
                    <td>{LABEL[r.type]}</td><td>{bench(r.benchmarkId)?.name || 'Supprimé'}</td><td>{r.by}</td>
                    <td><StatusChip status={r.status} label={RESULT[r.status]} />{r.reason && <> <span className="mu">{r.reason}</span></>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </>
  )
}
