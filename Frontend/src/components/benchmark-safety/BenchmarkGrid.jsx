import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useRole } from '../common/RoleContext'
import { useM4 } from './M4Provider.jsx'

const PEN = (<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M12 20h9" /><path d="M16.5 3.5a2.1 2.1 0 013 3L7 19l-4 1 1-4z" /></svg>)
const BIN = (<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M3 6h18" /><path d="M8 6V4h8v2" /><path d="M19 6l-1 14H6L5 6" /></svg>)

// Cartes des benchmarks. Utilisateur : il DEMANDE (validation, suppression). Administrateur : il supprime directement.
export default function BenchmarkGrid({ items }) {
  const navigate = useNavigate()
  const [confirmId, setConfirmId] = useState(null)
  const { isAdmin } = useRole()
  const { requests, requestAction, deleteBenchmark } = useM4()
  const pending = (id, type) => requests.find((r) => r.benchmarkId === id && r.type === type && r.status === 'PENDING')
  const refusal = (id) => {
    const r = requests.find((x) => x.benchmarkId === id && x.type === 'VALIDATE')
    return r && r.status === 'REFUSED' ? r : null
  }

  return (
    <div className="wf">
      <div className="wc new" role="button" tabIndex={0} onClick={() => navigate('/benchmark-safety/nouveau')}
        onKeyDown={(e) => e.key === 'Enter' && navigate('/benchmark-safety/nouveau')}>
        <b>Créer un benchmark</b>
        <span className="mu">Écrivez vos défis et choisissez les poids du score</span>
      </div>

      {items.map((b) => {
        const refused = b.status !== 'Validé' && refusal(b.id)
        const dot = b.status === 'Validé' ? 'v' : b.status === 'Prêt' ? 'p' : ''
        return (
          <div className="wc" key={b.id}>
            <b><button className="lk" style={{ color: 'var(--st)', textAlign: 'left' }}
              onClick={() => navigate(b.status === 'Validé' ? `/benchmark-safety/studio?id=${b.id}` : `/benchmark-safety/modifier?id=${b.id}`)}>{b.name}</button></b>
            <span className="mu">{b.description}</span>
            <span className="mu" style={{ marginTop: 'auto' }}>{b.kind} · {b.challenges.length} défis · {b.date}</span>
            {refused && <span className="mu" style={{ color: '#b91c1c' }}>Validation refusée : {refused.reason}</span>}
            <div className="f" style={{ flexWrap: 'wrap', gap: 6 }}>
              <span className={`dot ${dot}`}>{b.status}{b.status === 'Validé' ? ' · verrouillé' : ''}</span>
              <span style={{ display: 'flex', gap: 12, flexWrap: 'wrap' }}>
                {!isAdmin && b.status !== 'Validé' && (
                  pending(b.id, 'VALIDATE') ? <span className="mu">Validation demandée</span>
                  : b.status === 'Prêt' ? <button className="lk" onClick={() => requestAction('VALIDATE', b.id)}>Demander la validation</button>
                  : <span className="mu">À compléter avant validation</span>
                )}
                {isAdmin && confirmId === b.id ? (
                  <span role="alert" style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
                    <b style={{ color: '#b91c1c' }}>Supprimer définitivement ?</b>
                    <button className="lk" style={{ color: '#b91c1c' }} onClick={() => { deleteBenchmark(b.id); setConfirmId(null) }}>Oui, supprimer</button>
                    <button className="lk mu" onClick={() => setConfirmId(null)}>Annuler</button>
                  </span>
                ) : (
                  <button className="ib del" aria-label={isAdmin ? 'Supprimer le benchmark' : 'Demander la suppression'}
                    title={isAdmin ? 'Supprimer' : pending(b.id, 'DELETE') ? 'Suppression demandée' : 'Demander la suppression'}
                    disabled={!isAdmin && !!pending(b.id, 'DELETE')}
                    onClick={() => (isAdmin ? setConfirmId(b.id) : requestAction('DELETE', b.id))}>{BIN}</button>
                )}
                {b.status === 'Validé'
                  ? <span className="mu">Verrouillé</span>
                  : <button className="ib" aria-label="Modifier le benchmark" title="Modifier" onClick={() => navigate(`/benchmark-safety/modifier?id=${b.id}`)}>{PEN}</button>}
                <button className="lk" disabled={b.challenges.length === 0} title={b.challenges.length === 0 ? 'Ajoutez d’abord des défis' : undefined}
                  onClick={() => navigate(`/benchmark-safety/studio?id=${b.id}&tab=arene`)}>Arène</button>
                <button className="lk" onClick={() => navigate(`/benchmark-safety/studio?id=${b.id}&tab=res`)}>Résultats</button>
                <button className="lk" onClick={() => navigate(`/benchmark-safety/studio?id=${b.id}`)}>Ouvrir →</button>
              </span>
            </div>
          </div>
        )
      })}
    </div>
  )
}
