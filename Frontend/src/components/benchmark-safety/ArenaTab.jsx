import { useState } from 'react'
import StatusChip from '../common/StatusChip'
import VersionSelect from './VersionSelect.jsx'
import { AGENT_VERSIONS } from './mockData.js'
import { useM4 } from './M4Provider.jsx'
import { errorLabel } from '../../services/benchmarkApi.js'

// Onglet « Arène » : lancer une manche sur une version d'agent et suivre son statut
export default function ArenaTab({ benchmark: b }) {
  const { runs, launchRun, retryRun, scoreOf, m1Down } = useM4()
  const [picked, setVersionId] = useState(null)
  const versionId = picked ?? AGENT_VERSIONS[0]?.id // la liste est remplacée par les vrais agents de M1 quand ils sont chargés
  const last = runs.find((r) => r.versionId === versionId && r.benchmarkId === b.id)
  const busy = last && (last.status === 'PENDING' || last.status === 'RUNNING')
  const v = AGENT_VERSIONS.find((a) => a.id === versionId)

  return (
    <>
      <div className="ctl">
        <label className="mu">Version d’agent<br /><VersionSelect value={versionId} onChange={setVersionId} disabled={busy} /></label>
        <button className="pr" disabled={busy || !versionId || b.challenges.length === 0} onClick={() => launchRun(b.id, versionId)}>
          {busy ? '⟳ Manche en cours…' : '▶ Lancer une manche'}
        </button>
      </div>
      {b.challenges.length === 0 && <p className="mu">Ajoutez d’abord des défis dans l’onglet Défis.</p>}

      {!last && <div className="cd emp"><b className="t">Aucune manche pour cette version</b><p className="mu">Lancez une manche pour obtenir un score officiel.</p></div>}

      {last && (
        <div className="cd rr">
          {last.status === 'COMPLETED' ? (
            <>
              <div className="ring" style={{ '--p': scoreOf(last) }}><div><b>{scoreOf(last)}</b><small>/ 100</small></div></div>
              <div style={{ flex: 1, minWidth: 220 }}>
                <StatusChip status="COMPLETED" /> <span className="mu">Manche #{last.id} · {last.date}</span>
                <p className="mu" style={{ marginTop: 8 }}>Réussite {Math.round(last.successRate ?? v.rate)} % · Rapidité {Math.round(last.speedScore ?? v.speed)} · Économie {Math.round(last.economyScore ?? v.eco)}</p>
                <p className="mu">Score = {b.weights.success} % réussite + {b.weights.latency} % rapidité + {b.weights.cost} % économie</p>
              </div>
            </>
          ) : last.status === 'ERROR' ? (
            <div className="fc" role="alert" style={{ flex: 1, margin: 0 }}>
              <div><b>Manche non exécutée : {errorLabel(last.errorCode) || 'échec technique'}</b><p style={{ margin: '2px 0 0' }}>Statut ERROR{last.errorCode ? ` (${last.errorCode})` : ''}, aucune note. L’ancienne ligne reste dans l’onglet Manches.</p></div>
              <div className="ac">{last.retriedBy ? <span className="mu">Déjà relancée (#{last.retriedBy})</span> : <button className="pr" disabled={m1Down} onClick={() => retryRun(last)}>Réessayer maintenant</button>}</div>
            </div>
          ) : (
            <div style={{ flex: 1, minWidth: 220 }}>
              <StatusChip status={last.status} /> <span className="mu">Manche #{last.id} · {last.progress} / {last.total} défis corrigés</span>
              <div className="dots" aria-label={`${last.progress} défis corrigés sur ${last.total}`}>
                {Array.from({ length: last.total }, (_, i) => (
                  <i key={i} className={i < last.progress ? 'd ok' : i === last.progress ? 'd cur' : 'd'} title={`Défi ${i + 1}`} />
                ))}
              </div>
              <p className="mu">M4 a accepté la manche (202) et la corrige en arrière-plan.</p>
            </div>
          )}
        </div>
      )}
    </>
  )
}
