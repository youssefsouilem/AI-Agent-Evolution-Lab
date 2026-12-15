import { useToast } from '../common/ToastContext'
import { useM4 } from './M4Provider.jsx'

// État de M1 + bouton pour simuler une panne + avertissement de relances
export default function M1StatusBar() {
  const { m1Down, setM1Down, attempt } = useM4()
  const toast = useToast()
  return (
    <>
      <div className="top">
        <span className={`m1${m1Down ? ' dn' : ''}`} role="status">M1 : {m1Down ? 'injoignable' : 'opérationnel'}</span>
        <button className="bt sm" onClick={() => { setM1Down(!m1Down); toast(m1Down ? 'M1 est de retour.' : 'M1 simulé en panne.') }}>
          {m1Down ? 'Simuler le retour de M1' : 'Simuler une panne de M1'}
        </button>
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
