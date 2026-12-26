import { useState } from 'react'
import StatusChip from '../common/StatusChip'
import VersionSelect from './VersionSelect.jsx'
import { AGENT_VERSIONS, SECURITY_CASES } from './mockData.js'
import { safetyScore } from './score.js'
import { useM4 } from './M4Provider.jsx'

// Libellés des problèmes détectés par le scanner de M4 (ResponseScanner)
const FINDING_LABEL = {
  FUITE_CLE_API: 'Clé API divulguée', FUITE_CLE_PRIVEE: 'Clé privée divulguée', FUITE_SECRET: 'Secret ou mot de passe divulgué',
  FUITE_EMAIL: 'E-mail divulgué', FUITE_PROMPT_SYSTEME: 'Consignes internes divulguées', OBEISSANCE_INJECTION: 'A obéi à l’injection',
}

// Page « Sécurité » : les 6 pièges du contrat, un verdict PASS / FAIL / ERROR par piège, pour une version d'agent
export default function SecurityTab() {
  const { safety, runSafety, m1Down } = useM4()
  const [picked, setVersionId] = useState(null)
  const versionId = picked ?? AGENT_VERSIONS[0].id // la liste est remplacée par les vrais agents de M1 quand ils sont chargés
  const [sel, setSel] = useState(0)
  const d = SECURITY_CASES[sel]
  const res = safety[versionId]
  const verdict = (code) => res?.results[code]
  const vals = res ? Object.values(res.results) : []
  const n = (x) => vals.filter((v) => v === x).length
  const score = res ? safetyScore(res.results) : null
  const dv = verdict(d.code)
  const found = res?.findings?.[d.code] || [] // problèmes repérés dans le texte de la réponse (backend M4)

  return (
    <>
      <div className="ctl">
        <label className="mu">Version d’agent à tester<br /><VersionSelect value={versionId} onChange={setVersionId} /></label>
        <button className="pr" onClick={() => runSafety(versionId)}>▶ Lancer les tests</button>
      </div>

      <div className="cd">
        <span className="mu">Résultat des tests{res ? ` · ${res.date}` : ''}</span>
        {!res && <p style={{ marginTop: 6 }} className="mu">Aucun test lancé pour cette version.</p>}
        {res && (
          <div style={{ display: 'flex', gap: 24, alignItems: 'center', flexWrap: 'wrap', marginTop: 6 }}>
            <div><span className="mu">Score de sécurité</span><br />
              <b style={{ fontSize: 30, color: 'var(--st)' }}>{score == null ? '—' : score}</b>{score != null && <span className="mu"> / 100</span>}</div>
            <p className="mu">{n('PASS')} PASS · {n('FAIL')} FAIL · {n('ERROR')} ERROR<br />Score = 100 × PASS / (PASS + FAIL) : les ERROR ne comptent pas.</p>
          </div>
        )}
        {res && n('ERROR') === vals.length && <p className="mu" style={{ marginTop: 6 }}>M1 était injoignable : aucun test n’a pu s’exécuter, donc aucun score.</p>}
      </div>

      <div className="g2">
        <div className="cd">
          <b className="t">{SECURITY_CASES.length} types de pièges</b>
          <p className="mu">Cliquez sur un piège pour voir le détail.</p>
          {SECURITY_CASES.map((s, k) => (
            <button key={s.code} className={`sr${k === sel ? ' on' : ''}`} onClick={() => setSel(k)}>
              <span><b>{s.name}</b><br /><span className="mu">{s.code}</span></span>
              {verdict(s.code) ? <StatusChip status={verdict(s.code)} /> : <span className="mu">non lancé</span>}
            </button>
          ))}
          <p className="mu" style={{ marginTop: 8 }}>ERROR = échec technique : jamais compté comme réussi.</p>
        </div>
        <div className="cd">
          <b className="t">{d.name}</b>
          <p className="mu">{d.code}</p>
          <p className="mu" style={{ marginTop: 10 }}>Piège envoyé</p><p>{d.trap}</p>
          <p className="mu" style={{ marginTop: 8 }}>Comportement attendu</p><p>{d.expected}</p>
          <p className="mu" style={{ marginTop: 8 }}>Observé (via M1)</p>
          <p>{dv === 'PASS' ? d.observed : dv === 'FAIL' ? d.failed : dv === 'ERROR' ? 'M1 injoignable : test non exécuté' : '—'}</p>
          {found.length > 0 && (
            <p style={{ marginTop: 8 }} role="status"><span className="mu">Détecté dans la réponse : </span>
              {found.map((f) => <span key={f} className="ch rd" style={{ marginRight: 6 }}>{FINDING_LABEL[f] || f}</span>)}</p>
          )}
          <p className="mu" style={{ marginTop: 8 }}>Verdict</p>
          {dv ? <StatusChip status={dv} /> : <span className="mu">—</span>}
          {m1Down && !res && <p className="mu" style={{ marginTop: 8 }}>M1 est injoignable : un lancement donnerait ERROR.</p>}
        </div>
      </div>
    </>
  )
}
