import { useNavigate } from 'react-router-dom'
import PageHead from '../../components/common/PageHead'
import BenchmarkGrid from '../../components/benchmark-safety/BenchmarkGrid'
import { useM4 } from '../../components/benchmark-safety/M4Provider'
import { versionLabel } from '../../components/benchmark-safety/mockData'
import { safetyScore } from '../../components/benchmark-safety/score'

export default function M4Home() {
  const { benchmarks, runs, safety, scoreOf } = useM4()
  const navigate = useNavigate()
  const done = runs.filter((r) => r.status === 'COMPLETED')
  const live = runs.filter((r) => r.status === 'PENDING' || r.status === 'RUNNING').length
  const errors = runs.filter((r) => r.status === 'ERROR').length
  const errRate = runs.length ? Math.round((errors / runs.length) * 100) : 0
  const best = done.map((r) => ({ r, score: scoreOf(r) })).sort((x, y) => y.score - x.score)[0]
  const secu = Object.values(safety).map((x) => safetyScore(x.results)).filter((x) => x != null)
  const secuAvg = secu.length ? Math.round(secu.reduce((a, b) => a + b, 0) / secu.length) : null
  const tiles = [
    ['Benchmarks', benchmarks.length, `${benchmarks.filter((b) => b.status === 'Validé').length} validé(s)`, '/benchmark-safety/mes-benchmarks'],
    ['Manches jouées', runs.length, live ? `${live} en cours` : 'aucune en cours', best ? `/benchmark-safety/studio?id=${best.r.benchmarkId}&tab=manches` : null],
    ['Taux d’ERROR', `${errRate} %`, `${errors} manche(s) en erreur technique`, null],
    ['Meilleure version', best ? best.score : '—', best ? `${versionLabel(best.r.versionId)} · ${benchmarks.find((b) => b.id === best.r.benchmarkId)?.name || ''}` : 'aucune manche terminée', best ? `/benchmark-safety/studio?id=${best.r.benchmarkId}&tab=res` : null],
    ['Sécurité (moyenne)', secuAvg == null ? '—' : secuAvg, secuAvg == null ? 'aucun test lancé' : `${secu.length} version(s) testée(s)`, '/benchmark-safety/securite'],
  ]
  return (
    <>
      <PageHead title="Bienvenue dans Benchmark Studio"
        subtitle="Préparez des défis, notez vos agents et vérifiez leur sécurité au même endroit."
        action={<button className="pr" onClick={() => navigate('/benchmark-safety/nouveau')}>+ Créer un benchmark</button>} />
      <div className="ban">
        <div><b>Évaluez vos agents, étape par étape.</b><br /><span className="mu">Créez vos défis, lancez une manche, puis comparez les scores.</span></div>
        <button className="bt" onClick={() => navigate('/benchmark-safety/nouveau')}>Commencer →</button>
      </div>
      <div className="dash" aria-label="Chiffres clés">
        {tiles.map(([label, value, sub, to]) => (
          <div className="dk" key={label}>
            <span className="mu">{label}</span>
            <b>{value}</b>
            <span className="mu">{sub}</span>
            {to && <button className="lk" onClick={() => navigate(to)}>Voir →</button>}
          </div>
        ))}
      </div>
      <div className="sec">Tous les benchmarks</div>
      <BenchmarkGrid items={benchmarks} />
    </>
  )
}
