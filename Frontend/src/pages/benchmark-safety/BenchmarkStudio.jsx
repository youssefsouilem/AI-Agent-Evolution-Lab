import { useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { USE_API, useM4 } from '../../components/benchmark-safety/M4Provider'
import DefisTab from '../../components/benchmark-safety/DefisTab'
import ArenaTab from '../../components/benchmark-safety/ArenaTab'
import ResultsTab from '../../components/benchmark-safety/ResultsTab'
import Breadcrumb from '../../components/benchmark-safety/Breadcrumb'
import RunsTab from '../../components/benchmark-safety/RunsTab'
import M1AgentsPanel from '../../components/benchmark-safety/M1AgentsPanel'

// Le benchmark ouvert vient de l'adresse : /benchmark-safety/studio?id=1
export default function BenchmarkStudio() {
  const { benchmarks } = useM4()
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const first = params.get('tab')
  const [tab, setTab] = useState(['defis', 'arene', 'manches', 'res'].includes(first) ? first : 'defis') // ex. ?tab=arene
  const b = benchmarks.find((x) => x.id === +params.get('id')) || benchmarks[0]

  if (!b) {
    return <div className="cd emp"><b className="t">Aucun benchmark pour l’instant</b>
      <p className="mu" style={{ margin: '6px 0 12px' }}>Créez votre premier benchmark pour évaluer un agent.</p>
      <button className="pr" onClick={() => navigate('/benchmark-safety/nouveau')}>+ Créer un benchmark</button></div>
  }
  const tabs = [['defis', `Défis (${b.challenges.length})`], ['arene', 'Arène'], ['manches', 'Manches'], ['res', 'Résultats']]

  return (
    <>
      <div className="sh">
        <button className="bt" aria-label="Retour aux benchmarks" onClick={() => navigate('/benchmark-safety/mes-benchmarks')}>←</button>
        <span className="sq">✦</span>
        <div>
          <Breadcrumb items={[{ label: 'Mes benchmarks', to: '/benchmark-safety/mes-benchmarks' }, { label: b.name, to: `/benchmark-safety/studio?id=${b.id}` }, { label: tabs.find(([k]) => k === tab)[1] }]} />
          <div className="st2">{b.name}</div>
        </div>
      </div>
      <div className="tabs" role="tablist">
        {tabs.map(([key, label]) => (
          <button key={key} role="tab" aria-selected={tab === key} className={`tb${tab === key ? ' on' : ''}`} onClick={() => setTab(key)}>{label}</button>
        ))}
      </div>
      {tab === 'defis' && <DefisTab benchmark={b} />}
      {tab === 'arene' && USE_API && <M1AgentsPanel />}
      {tab === 'arene' && <ArenaTab benchmark={b} />}
      {tab === 'manches' && <RunsTab benchmark={b} />}
      {tab === 'res' && <ResultsTab benchmark={b} />}
    </>
  )
}
