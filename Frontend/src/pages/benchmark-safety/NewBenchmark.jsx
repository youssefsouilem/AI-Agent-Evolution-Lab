import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import Breadcrumb from '../../components/benchmark-safety/Breadcrumb'
import PageHead from '../../components/common/PageHead'
import { useM4 } from '../../components/benchmark-safety/M4Provider'

const KIND = 'Défis manuels' // un seul type : les défis s’écrivent à la main
const FIELDS = [['success', 'Réussite'], ['latency', 'Rapidité'], ['cost', 'Économie']]

export default function NewBenchmark() {
  const { addBenchmark } = useM4()
  const navigate = useNavigate()
  const [name, setName] = useState('')
  const [w, setW] = useState({ success: 70, latency: 20, cost: 10 })
  const total = w.success + w.latency + w.cost

  const create = async () => {
    const id = await addBenchmark({ name: name.trim(), kind: KIND, weights: w }) // synchrone en démo, asynchrone avec le backend
    if (id != null) navigate(`/benchmark-safety/studio?id=${id}`)
  }

  return (
    <>
      <Breadcrumb items={[{ label: 'Mes benchmarks', to: '/benchmark-safety/mes-benchmarks' }, { label: 'Nouveau benchmark' }]} />
      <PageHead title="Nouveau benchmark" subtitle="Donnez un nom et choisissez les poids du score. Vous écrirez ensuite vos défis. M1 fournit les versions d’agents à tester." />
      <div className="cd" style={{ maxWidth: 760 }}>
        <b className="t">Nom et poids du score</b>
        <div style={{ margin: '10px 0' }}>
          <input placeholder="Nom du benchmark" value={name} onChange={(e) => setName(e.target.value)} aria-label="Nom du benchmark" />
        </div>
        {FIELDS.map(([key, label]) => (
          <div className="wrw" key={key}>
            <span>{label}</span>
            <input type="range" min="0" max="100" step="5" value={w[key]} onChange={(e) => setW({ ...w, [key]: +e.target.value })} aria-label={label} />
            <output>{w[key]} %</output>
          </div>
        ))}
        <div className={`tot ${total === 100 ? 'okk' : 'bad'}`} role="status">
          Total : {total} %{total === 100 ? ' ✓' : ' · le total doit faire 100 %'}
        </div>
        <div className="ctl" style={{ marginTop: 12 }}>
          <button className="bt" onClick={() => navigate('/benchmark-safety/mes-benchmarks')}>← Annuler</button>
          <button className="bt" onClick={() => setW({ success: 70, latency: 20, cost: 10 })}>Valeurs par défaut (70 / 20 / 10)</button>
          <button className="pr" disabled={total !== 100 || !name.trim()} onClick={create}>Créer le benchmark →</button>
        </div>
      </div>
    </>
  )
}
