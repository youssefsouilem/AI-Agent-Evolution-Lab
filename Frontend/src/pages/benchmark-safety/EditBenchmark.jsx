import { useState } from 'react'
import { Navigate, useNavigate, useSearchParams } from 'react-router-dom'
import Breadcrumb from '../../components/benchmark-safety/Breadcrumb'
import PageHead from '../../components/common/PageHead'
import { useM4 } from '../../components/benchmark-safety/M4Provider'

const FIELDS = [['success', 'Réussite'], ['latency', 'Rapidité'], ['cost', 'Économie']]

// Écran « Modifier » : /benchmark-safety/modifier?id=2 (nom, description, poids ; les défis se gèrent dans le studio)
export default function EditBenchmark() {
  const { benchmarks, updateBenchmark } = useM4()
  const [params] = useSearchParams()
  const b = benchmarks.find((x) => x.id === +params.get('id'))
  if (!b) return <Navigate to="/benchmark-safety/mes-benchmarks" replace />
  if (b.status === 'Validé') return <Navigate to={`/benchmark-safety/studio?id=${b.id}`} replace />
  return <EditForm key={b.id} b={b} onSave={updateBenchmark} />
}

function EditForm({ b, onSave }) {
  const navigate = useNavigate()
  const [name, setName] = useState(b.name)
  const [description, setDescription] = useState(b.description || '')
  const [w, setW] = useState(b.weights)
  const total = w.success + w.latency + w.cost
  const save = async () => {
    const ok = await onSave(b.id, { name: name.trim(), description: description.trim(), weights: w })
    if (ok) navigate('/benchmark-safety/mes-benchmarks')
  }
  return (
    <>
      <Breadcrumb items={[{ label: 'Mes benchmarks', to: '/benchmark-safety/mes-benchmarks' }, { label: `Modifier « ${b.name} »` }]} />
      <PageHead title="Modifier le benchmark" subtitle="Changez le nom, la description ou les poids du score. Les défis se gèrent dans le studio." />
      <div className="cd" style={{ maxWidth: 760 }}>
        <b className="t">Informations du benchmark</b>
        <div style={{ margin: '10px 0' }}>
          <label htmlFor="bn" className="mu" style={{ display: 'block', fontWeight: 600, marginBottom: 4 }}>Nom du benchmark</label>
          <input id="bn" value={name} onChange={(e) => setName(e.target.value)} />
        </div>
        <div style={{ margin: '10px 0' }}>
          <label htmlFor="bd" className="mu" style={{ display: 'block', fontWeight: 600, marginBottom: 4 }}>Description</label>
          <input id="bd" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="À quoi sert ce benchmark ?" />
        </div>
        <p className="mu">Type : {b.kind} (non modifiable) · État : {b.status}. Un benchmark « Validé » est verrouillé.</p>
        <div className="sec" style={{ marginTop: 14 }}>Poids du score</div>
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
          <button className="bt" onClick={() => navigate(`/benchmark-safety/studio?id=${b.id}`)}>Gérer les défis →</button>
          <button className="pr" disabled={total !== 100 || !name.trim()} onClick={save}>Enregistrer les modifications</button>
        </div>
      </div>
    </>
  )
}
