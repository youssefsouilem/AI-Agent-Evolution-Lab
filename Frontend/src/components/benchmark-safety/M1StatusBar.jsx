import { useM4 } from './M4Provider.jsx'

// État réel de M1 (lu par M4) + avertissement de relances
export default function M1StatusBar() {
  const { m1Down, attempt } = useM4()
  return (
    <>
      <div className="top">
        <span className={`m1${m1Down ? ' dn' : ''}`} role="status">M1 : {m1Down ? 'injoignable' : 'opérationnel'}</span>
      </div>
      {attempt && (
        <div className="at" role="status">
          <div style={{ flex: 1 }}>
            <b>Tentative {attempt.n} sur 3</b> · M1 ne répond pas. Nouvelle tentative dans {attempt.wait} s.
            <div className="br" style={{ marginTop: 8 }}><i style={{ width: `${(attempt.n / 3) * 100}%` }} /></div>
          </div>
        </div>
      )}
      {m1Down && (
        <div className="ob" role="alert">
          <div><b>M1 (Agent Management) ne répond pas</b><br />Vous pouvez créer des benchmarks et consulter les résultats. Les manches sont suspendues et ne produisent jamais de faux score.</div>
        </div>
      )}
    </>
  )
}
