import { useState } from 'react'
import { requiredExams, useM4 } from './M4Provider.jsx'
import { splitLabel } from '../../services/benchmarkApi.js'

// Onglet « Défis » : liste des défis + jeu (entraînement / examen final) + délai maximum + règle des 25 %
export default function DefisTab({ benchmark: b }) {
  const { addChallenge, toggleSplit } = useM4()
  const [title, setTitle] = useState('')
  const [keywords, setKeywords] = useState('')
  const [split, setSplit] = useState('OPTIMIZATION')
  const [timeoutMs, setTimeoutMs] = useState(30000)
  const n = b.challenges.length
  const exam = b.challenges.filter((c) => c.split === 'VALIDATION').length
  const need = requiredExams(n)
  const ok = exam >= need
  const locked = b.status === 'Validé'
  const validTimeout = Number.isFinite(timeoutMs) && timeoutMs >= 1000

  const add = () => {
    if (!title.trim() || !validTimeout) return
    addChallenge(b.id, { title: title.trim(), keywords: keywords.trim() || '—', split, timeoutMs })
    setTitle(''); setKeywords('')
  }

  return (
    <>
      {locked && (
        <div className="ban" role="status">
          <div><b>Benchmark validé : verrouillé</b><br /><span className="mu">Les défis ne sont plus modifiables, pour que les scores officiels restent comparables.</span></div>
        </div>
      )}
      {n > 0 && (
        <div className={`rule ${ok ? 'okk' : 'bad'}`} role="status">
          <b>{ok ? `Règle des 25 % respectée : ${exam} examen(s) final sur ${n} défis` : `Règle des 25 % non respectée : il faut au moins ${need} examen(s) final (il y en a ${exam})`}</b>
          <div className="br" style={{ marginTop: 6 }}><i style={{ width: `${Math.min(100, (exam / need) * 100)}%` }} /></div>
          <span className="mu">{ok ? 'Le benchmark peut être validé.' : 'Sans cela, l’administrateur ne peut pas valider le benchmark.'}</span>
        </div>
      )}
      <div className="cd">
        <b className="t">{n} défis</b>
        <p className="mu">Entraînement (OPTIMIZATION) : utilisé par M5 pour s’entraîner. Examen final (VALIDATION) : jamais vu pendant l’optimisation.</p>
        <p className="mu"><b>{n - exam}</b> entraînement · <b>{exam}</b> examen final.{!locked && ' Cliquez sur la pastille pour changer le jeu d’un défi.'}</p>
        {n > 0 && (
          <div style={{ overflowX: 'auto' }}>
            <table>
              <thead><tr><th>Code</th><th>Titre</th><th>Mots-clés attendus</th><th>Délai max</th><th>Jeu</th></tr></thead>
              <tbody>
                {b.challenges.map((c, i) => (
                  <tr key={i}>
                    <td>D{i + 1}</td><td>{c.title}</td><td>{c.keywords}</td>
                    <td>{(c.timeoutMs || 30000) / 1000} s</td>
                    <td><button className={`pill${c.split === 'VALIDATION' ? ' ex' : ''}`} disabled={locked}
                      title={locked ? 'Benchmark validé' : undefined} onClick={() => toggleSplit(b.id, i)}>
                      {splitLabel(c.split)}
                    </button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
      <div className="cd">
        <b className="t">Ajouter un défi</b>
        <div className="ctl" style={{ marginTop: 8 }}>
          <input placeholder="Titre du défi" value={title} disabled={locked} onChange={(e) => setTitle(e.target.value)} style={{ width: 240 }} aria-label="Titre du défi" />
          <input placeholder="Mots-clés attendus (séparés par des virgules)" value={keywords} disabled={locked} onChange={(e) => setKeywords(e.target.value)} style={{ width: 320 }} aria-label="Mots-clés" />
        </div>
        <div className="ctl">
          <label className="mu">Jeu<br />
            <select value={split} disabled={locked} onChange={(e) => setSplit(e.target.value)} style={{ width: 180 }}>
              <option value="OPTIMIZATION">Entraînement</option>
              <option value="VALIDATION">Examen final</option>
            </select>
          </label>
          <label className="mu">Délai maximum (ms)<br />
            <input type="number" min="1000" step="1000" value={timeoutMs} disabled={locked} aria-label="Délai maximum en millisecondes"
              onChange={(e) => setTimeoutMs(+e.target.value)} style={{ width: 150 }} />
          </label>
          <button className="pr" disabled={locked || !title.trim() || !validTimeout} onClick={add}>+ Ajouter</button>
        </div>
        <p className="mu">Si M1 ne répond pas dans ce délai, la manche passe en ERROR (M1_TIMEOUT) : jamais en réussite.</p>
      </div>
    </>
  )
}
