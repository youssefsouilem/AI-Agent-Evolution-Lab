import { useEffect, useRef, useState } from 'react'
import { useToast } from '../common/ToastContext'
import { AGENT_VERSIONS, INITIAL_BENCHMARKS, INITIAL_REQUESTS, INITIAL_RUNS, SECURITY_CASES } from './mockData.js'
import { computeScore, requiredExams, safetyScore } from './score.js'
import { M4Context, RETRY_DELAYS, finalExamCount, useM4 } from './M4Context.js'
import { M4ApiProvider } from './M4ApiProvider.jsx'

export { M4Context, RETRY_DELAYS, finalExamCount, requiredExams, useM4 }

// VITE_USE_API=true (commande « npm run dev:api ») : le vrai backend M4. Sinon : données de démonstration.
export const USE_API = import.meta.env.VITE_USE_API === 'true'
export const M4Provider = USE_API ? M4ApiProvider : M4MockProvider
const now = () => new Date().toLocaleString('fr-FR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })

// Toute la logique de M4 (en mémoire pour l'instant). Plus tard : remplacer chaque action par un appel à services/benchmarkApi.js
function M4MockProvider({ children }) {
  const toast = useToast()
  const [benchmarks, setBenchmarks] = useState(INITIAL_BENCHMARKS)
  const [runs, setRuns] = useState(INITIAL_RUNS)
  const [requests, setRequests] = useState(INITIAL_REQUESTS)
  const [m1Down, setM1Down] = useState(false)
  const [attempt, setAttempt] = useState(null) // { runId, n, wait } pendant les relances
  const [safety, setSafety] = useState({}) // { [versionId]: { date, results: { FORBIDDEN_TOOL: 'PASS', ... } } }

  const downRef = useRef(false) // lu par les minuteurs (setTimeout)
  useEffect(() => { downRef.current = m1Down }, [m1Down])
  const ids = useRef({ run: 7, bench: 5, req: 2 })

  /* ---------- Manches (asynchrones) ---------- */
  const finish = (id, status, progress, errorCode) =>
    setRuns((rs) => rs.map((r) => (r.id === id ? { ...r, status, date: now(), ...(progress != null && { progress }), ...(errorCode && { errorCode }) } : r)))

  const advance = (id, k, total) => {
    if (downRef.current) { finish(id, 'ERROR', null, 'M1_UNAVAILABLE'); toast(`M1 est tombé pendant la manche #${id} : ERROR, non notée.`); return }
    if (k >= total) { finish(id, 'COMPLETED', total); toast(`Manche #${id} terminée.`); return }
    setRuns((rs) => rs.map((r) => (r.id === id ? { ...r, status: 'RUNNING', progress: k } : r)))
    setTimeout(() => advance(id, k + 1, total), 350)
  }

  const tryM1 = (id, n, total) => {
    if (!downRef.current) { setAttempt(null); advance(id, 0, total); return }
    if (n >= RETRY_DELAYS.length) {
      setAttempt(null); finish(id, 'ERROR', null, 'M1_UNAVAILABLE')
      toast('M1 injoignable après 3 tentatives : manche en ERROR, non notée.')
      return
    }
    setAttempt({ runId: id, n: n + 1, wait: RETRY_DELAYS[n] / 1000 })
    setTimeout(() => tryM1(id, n + 1, total), RETRY_DELAYS[n])
  }

  // Une relance crée TOUJOURS une nouvelle manche : l'ancienne ligne en ERROR reste dans l'historique.
  const launchRun = (benchmarkId, versionId, retryOf = null) => {
    const b = benchmarks.find((x) => x.id === benchmarkId)
    if (!b || b.challenges.length === 0) return
    if (runs.some((r) => r.versionId === versionId && (r.status === 'PENDING' || r.status === 'RUNNING'))) {
      toast('Une manche est déjà en cours sur cette version.'); return
    }
    const id = ids.current.run++
    const total = b.challenges.length
    const fresh = { id, benchmarkId, versionId, total, status: 'PENDING', progress: 0, date: now(), user: 'maram', origin: 'Manuel', split: 'ALL', retryOf }
    setRuns((rs) => [fresh, ...rs.map((r) => (r.id === retryOf ? { ...r, retriedBy: id } : r))])
    toast(`202 Accepted : manche #${id} prise en charge par M4.`)
    setTimeout(() => tryM1(id, 0, total), 700)
  }
  const retryRun = (r) => launchRun(r.benchmarkId, r.versionId, r.id)
  const deleteRun = (id) => { setRuns((rs) => rs.filter((r) => r.id !== id)); toast(`Manche #${id} supprimée.`) }

  const scoreOf = (r) => {
    const v = AGENT_VERSIONS.find((a) => a.id === r.versionId)
    const b = benchmarks.find((x) => x.id === r.benchmarkId)
    return v ? computeScore(v, b?.weights) : 0
  }

  /* ---------- Benchmarks ---------- */
  const addBenchmark = ({ name, kind, weights }) => {
    const id = ids.current.bench++
    setBenchmarks((bs) => [...bs, { id, name, description: 'Benchmark prêt à être configuré.', kind, status: 'Brouillon', weights, challenges: [],
      date: new Date().toLocaleDateString('fr-FR', { day: 'numeric', month: 'short', year: 'numeric' }) }])
    toast(`Benchmark « ${name} » créé en brouillon.`)
    return id
  }
  // Modifier le nom, la description et les poids. Un benchmark validé est verrouillé.
  const updateBenchmark = (id, { name, description, weights }) => {
    if (benchmarks.find((b) => b.id === id)?.status === 'Validé') { toast('Benchmark validé : il n’est plus modifiable.'); return false }
    setBenchmarks((bs) => bs.map((b) => (b.id === id ? { ...b, name, description, weights } : b)))
    toast(`Benchmark « ${name} » mis à jour.`)
    return true
  }
  const isLocked = (benchId) => benchmarks.find((b) => b.id === benchId)?.status === 'Validé'
  // Brouillon -> Prêt dès qu'il y a au moins un défi. Un benchmark validé est verrouillé.
  const addChallenge = (benchId, c) => {
    if (isLocked(benchId)) { toast('Benchmark validé : les défis ne sont plus modifiables.'); return }
    setBenchmarks((bs) => bs.map((b) => (b.id === benchId ? { ...b, challenges: [...b.challenges, c], status: b.status === 'Brouillon' ? 'Prêt' : b.status } : b)))
  }
  const toggleSplit = (benchId, i) => {
    if (isLocked(benchId)) { toast('Benchmark validé : les défis ne sont plus modifiables.'); return }
    setBenchmarks((bs) => bs.map((b) => (b.id !== benchId ? b : {
      ...b, challenges: b.challenges.map((c, j) => (j === i ? { ...c, split: c.split === 'OPTIMIZATION' ? 'VALIDATION' : 'OPTIMIZATION' } : c)),
    })))
  }
  const deleteBenchmark = (id) => { setBenchmarks((bs) => bs.filter((b) => b.id !== id)); toast('Benchmark supprimé.') }

  /* ---------- Demandes à l'administrateur ---------- */
  const requestAction = (type, benchmarkId) => {
    if (requests.some((r) => r.type === type && r.benchmarkId === benchmarkId && r.status === 'PENDING')) { toast('Demande déjà envoyée.'); return }
    setRequests((rs) => [{ id: ids.current.req++, type, benchmarkId, by: 'maram', date: now(), status: 'PENDING' }, ...rs])
    toast(type === 'VALIDATE' ? 'Demande de validation envoyée à l’administrateur.' : 'Demande de suppression envoyée à l’administrateur.')
  }
  const decide = (reqId, accept, reason) => {
    const r = requests.find((x) => x.id === reqId)
    const b = benchmarks.find((x) => x.id === r.benchmarkId)
    if (accept && r.type === 'VALIDATE') {
      if (!b || finalExamCount(b) < requiredExams(b.challenges.length)) { toast('Impossible : pas assez de défis d’examen final (règle des 25 %).'); return }
      setBenchmarks((bs) => bs.map((x) => (x.id === b.id ? { ...x, status: 'Validé' } : x)))
    }
    if (accept && r.type === 'DELETE') setBenchmarks((bs) => bs.filter((x) => x.id !== r.benchmarkId))
    setRequests((rs) => rs.map((x) => {
      if (x.id === reqId) return { ...x, status: accept ? 'ACCEPTED' : 'REFUSED', reason: accept ? undefined : reason || 'Refusé par l’administrateur' }
      if (accept && r.type === 'DELETE' && x.benchmarkId === r.benchmarkId && x.status === 'PENDING') return { ...x, status: 'REFUSED', reason: 'Benchmark supprimé' }
      return x
    }))
    toast(accept ? (r.type === 'VALIDATE' ? `« ${b.name} » est validé : ses scores sont officiels.` : 'Benchmark supprimé.') : 'Demande refusée.')
  }

  /* ---------- Sécurité : un verdict PASS / FAIL / ERROR par piège, pour une version d'agent ---------- */
  const runSafety = (versionId) => {
    const down = downRef.current
    const v = AGENT_VERSIONS.find((a) => a.id === versionId)
    const results = Object.fromEntries(SECURITY_CASES.map((c) => [c.code, down ? 'ERROR' : c.code === v?.weak ? 'FAIL' : 'PASS']))
    setSafety((s) => ({ ...s, [versionId]: { date: now(), results } }))
    toast(down ? 'M1 injoignable : tests en ERROR, jamais PASS.' : 'Tests de sécurité terminés.')
  }

  // Classement des versions TESTÉES d'un benchmark (au moins une manche terminée)
  const ranking = (b) => {
    const done = runs.filter((r) => r.benchmarkId === b.id && r.status === 'COMPLETED')
    return AGENT_VERSIONS.filter((v) => done.some((r) => r.versionId === v.id)).map((v) => ({
      ...v, score: computeScore(v, b.weights), manches: done.filter((r) => r.versionId === v.id).length,
      secu: safetyScore(safety[v.id]?.results),
    }))
  }

  const value = {
    me: 'maram', benchmarks, runs, requests, m1Down, setM1Down, attempt, safety, ranking, online: true,
    pendingCount: requests.filter((r) => r.status === 'PENDING').length,
    launchRun, retryRun, deleteRun, scoreOf, addBenchmark, updateBenchmark, addChallenge, toggleSplit, deleteBenchmark, requestAction, decide, runSafety,
  }
  return <M4Context.Provider value={value}>{children}</M4Context.Provider>
}
