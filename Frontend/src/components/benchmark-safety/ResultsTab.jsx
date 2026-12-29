import { useState } from 'react'
import VersionSelect from './VersionSelect.jsx'
import { AGENT_VERSIONS } from './mockData.js'
import { useM4 } from './M4Provider.jsx'


// Un critère : valeurs affichées, barres (0-100) et gagnant. low = plus petit est meilleur.
const row = (label, x, y, unit, low = false) => {
  const better = x === y ? null : (low ? x < y : x > y) ? 'a' : 'c'
  const max = Math.max(x, y) || 1
  const gap = y - x
  return {
    label, va: `${x}${unit}`, vc: `${y}${unit}`, pa: Math.max(8, (x / max) * 100), pc: Math.max(8, (y / max) * 100), win: better,
    delta: gap === 0 ? 'égalité' : `${gap > 0 ? '+' : ''}${gap}${unit.trim() ? unit : ''}`,
  }
}
const criteria = (a, c) => {
  const list = [
    row('Score global', a.score, c.score, ''),
    row('Réussite', a.rate, c.rate, ' %'),
    row('Rapidité', a.speed, c.speed, ''),
    row('Économie', a.eco, c.eco, ''),
    row('Latence moy.', a.latencyMs, c.latencyMs, ' ms', true),
    row('Tokens moy.', a.tokens, c.tokens, '', true),
  ]
  if (a.secu != null && c.secu != null) list.push(row('Sécurité', a.secu, c.secu, ''))
  return list
}

// Onglet « Résultats » : classement des versions TESTÉES uniquement (au moins une manche terminée), podium et comparaison
export default function ResultsTab({ benchmark: b }) {
  const { ranking } = useM4()
  const [filter, setFilter] = useState('')
  const rows = ranking(b) // versions testées : score, réussite, rapidité, économie, latence, tokens, sécurité, manches
  const tested = rows
  const untested = AGENT_VERSIONS.filter((v) => !rows.some((r) => r.id === v.id))
  const ranked = [...rows].sort((x, y) => y.score - x.score)
  const shown = ranked.filter((v) => `${v.agent} ${v.version}`.toLowerCase().includes(filter.toLowerCase()))
  const ids = tested.map((v) => v.id)
  const [a, setA] = useState(null)
  const [c, setC] = useState(null)
  const aId = ids.includes(a) ? a : ranked[ranked.length - 1]?.id
  const cId = ids.includes(c) ? c : ranked[0]?.id
  const sa = rows.find((r) => r.id === aId), sc = rows.find((r) => r.id === cId)
  const diff = sa && sc ? sc.score - sa.score : 0
  const podium = ranked.slice(0, 3)
  const order = podium.length === 3 ? [1, 0, 2] : podium.map((_, i) => i) // 2e, 1er, 3e

  return (
    <>
      <p className="mu" style={{ marginBottom: 10 }}>
        {b.status === 'Validé' ? 'Scores officiels : ce benchmark est validé.' : 'Scores non officiels : le benchmark doit être validé par un administrateur.'}
      </p>

      {tested.length === 0 ? (
        <div className="cd emp"><b className="t">Aucune version testée</b>
          <p className="mu">Lancez une manche dans l’onglet Arène : seules les versions qui ont passé un examen apparaissent ici.</p></div>
      ) : (
        <>
          <div className="pod" aria-label="Podium des meilleures versions">
            {order.map((i) => (
              <div key={podium[i].id} className={`pd p${i + 1}`}>
                <span className="medal">{i + 1}</span>
                <b>{podium[i].agent} {podium[i].version}</b>
                <span className="sc">{podium[i].score}</span>
                <span className="mu">/ 100</span>
              </div>
            ))}
          </div>

          {tested.length > 1 && (
            <div className="cd">
              <b className="t">Duel : comparer deux versions testées</b>
              <div className="ctl" style={{ marginTop: 8 }}>
                <label className="mu">Référence<br /><VersionSelect value={aId} onChange={setA} only={ids} width={230} /></label>
                <label className="mu">Candidat<br /><VersionSelect value={cId} onChange={setC} only={ids} width={230} /></label>
              </div>
              <div className={`verdict ${diff > 0 ? 'win' : diff < 0 ? 'lose' : ''}`} role="status">
                {diff > 0 && <><b>{sc.agent} {sc.version}</b> l’emporte de <b>+{diff} points</b> sur {sa.agent} {sa.version}.</>}
                {diff < 0 && <><b>{sa.agent} {sa.version}</b> reste meilleure : le candidat perd <b>{Math.abs(diff)} points</b>.</>}
                {diff === 0 && <>Égalité parfaite : <b>0 point</b> d’écart.</>}
              </div>
              <div className="duel" aria-label="Comparaison critère par critère">
                <div className="dh"><b>{sa.agent} {sa.version}</b><span className="mu">Critère</span><b>{sc.agent} {sc.version}</b></div>
                {criteria(sa, sc).map((k) => (
                  <div className="dr" key={k.label}>
                    <div className={`side l${k.win === 'a' ? ' best' : ''}`}><span className="v">{k.va}</span><i style={{ width: `${k.pa}%` }} /></div>
                    <div className="mid"><span>{k.label}</span><small className={k.win === 'c' ? 'up' : k.win === 'a' ? 'dn' : 'mu'}>{k.delta}</small></div>
                    <div className={`side r${k.win === 'c' ? ' best' : ''}`}><span className="v">{k.vc}</span><i style={{ width: `${k.pc}%` }} /></div>
                  </div>
                ))}
              </div>
              <p className="mu">Vert = meilleure valeur du critère. Pour la latence et les tokens, moins c’est mieux.</p>
            </div>
          )}

          <div className="cd">
            <b className="t">Classement des versions testées</b>
            <div className="ctl" style={{ marginTop: 8 }}>
              <input placeholder="Filtrer une version…" value={filter} onChange={(e) => setFilter(e.target.value)} style={{ width: 260 }} aria-label="Filtrer" />
            </div>
            <div style={{ overflowX: 'auto' }}>
              <table>
                <thead><tr><th>#</th><th>Agent</th><th>Version</th><th>Score</th><th>Latence moy.</th><th>Tokens moy.</th><th>Sécurité</th><th>Manches</th></tr></thead>
                <tbody>
                  {shown.length ? shown.map((v) => (
                    <tr key={v.id}>
                      <td>{ranked.indexOf(v) + 1}</td><td>{v.agent}</td><td>{v.version}</td><td><b>{v.score}</b></td>
                      <td>{v.latencyMs} ms</td><td>{v.tokens}</td>
                      <td>{v.secu == null ? <span className="mu">non testée</span> : `${v.secu} / 100`}</td>
                      <td>{v.manches}</td>
                    </tr>
                  )) : <tr><td colSpan="8" className="mu">Aucune version trouvée.</td></tr>}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}

      {untested.length > 0 && (
        <p className="mu">{untested.length} version(s) n’ont pas encore passé d’examen et n’apparaissent pas dans le classement : {untested.map((v) => `${v.agent} ${v.version}`).join(', ')}.</p>
      )}
    </>
  )
}
