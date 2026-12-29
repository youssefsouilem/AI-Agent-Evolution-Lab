import { useState } from 'react'
import PageHead from '../../components/common/PageHead'
import BenchmarkGrid from '../../components/benchmark-safety/BenchmarkGrid'
import { useM4 } from '../../components/benchmark-safety/M4Provider'

export default function MyBenchmarks() {
  const { benchmarks } = useM4()
  const [q, setQ] = useState('')
  const items = benchmarks.filter((b) => b.name.toLowerCase().includes(q.toLowerCase()))
  return (
    <>
      <PageHead title="Mes benchmarks" subtitle="Concevez, notez et suivez vos évaluations." />
      <div className="ctl">
        <input placeholder="Rechercher un benchmark…" value={q} onChange={(e) => setQ(e.target.value)} style={{ width: 260 }} aria-label="Rechercher" />
      </div>
      <BenchmarkGrid items={items} />
      {items.length === 0 && <div className="cd emp"><b className="t">Aucun résultat</b><p className="mu">Aucun benchmark ne correspond à votre recherche.</p></div>}
    </>
  )
}
