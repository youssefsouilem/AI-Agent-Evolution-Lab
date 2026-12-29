import { useCallback, useEffect, useRef, useState } from 'react'
import { useToast } from '../common/ToastContext'
import { useAuth } from '../common/AuthContext'
import { M4Context, finalExamCount, requiredExams } from './M4Context.js'
import { AGENT_VERSIONS } from './mockData.js'
import * as api from '../../services/benchmarkApi.js'
import { listAgents } from '../../services/agentApi.js'

const isLive = (r) => r.status === 'PENDING' || r.status === 'RUNNING'
const safe = (p, fallback) => p.catch(() => fallback)
let demoRemoved = false // avec le vrai backend, les versions de démonstration ne sont jamais affichées

// Même contrat que M4MockProvider, mais les données viennent du vrai backend M4 (port 8084).
// Les écrans ne changent pas : ils lisent toujours benchmarks, runs, requests, safety…
export function M4ApiProvider({ children }) {
  const toast = useToast()
  const { isAdmin, user } = useAuth()
  if (!demoRemoved) { AGENT_VERSIONS.length = 0; demoRemoved = true }
  const [benchmarks, setBenchmarks] = useState([])
  const [runs, setRuns] = useState([])
  const [requests, setRequests] = useState([])
  const [safety, setSafety] = useState({})
  const [safetyCases, setSafetyCases] = useState([])
  const [safetyRunning, setSafetyRunning] = useState(null) // version en cours de test
  const [rankings, setRankings] = useState({})
  const [m1Down, setM1DownState] = useState(false)
  const [online, setOnline] = useState(true)
  const warned = useRef(false)
  const [, setAgentsTick] = useState(0)

  api.setIdentity(user.name, isAdmin) // envoyé à chaque requête (en-têtes X-User / X-Role)

  const fail = useCallback((e) => toast(api.apiMessage(e)), [toast])

  const loadBenchmarks = useCallback(() => api.apiListBenchmarks().then(setBenchmarks), [])
  const loadRuns = useCallback(() => api.apiListRuns().then(setRuns), [])
  const loadRequests = useCallback(() => api.apiListRequests().then(setRequests), [])
  const loadSafety = useCallback(async () => {
    const entries = await Promise.all(AGENT_VERSIONS.map(async (v) => [v.id, await safe(api.apiSafetyReport(v.id), null)]))
    setSafety(Object.fromEntries(entries.filter(([, s]) => s)))
  }, [])
  const loadRankings = useCallback(async (list, allRuns) => {
    const ids = list.filter((b) => allRuns.some((r) => r.benchmarkId === b.id && r.status === 'COMPLETED')).map((b) => b.id)
    const entries = await Promise.all(ids.map(async (id) => [id, await safe(api.apiRanking(id), [])]))
    setRankings(Object.fromEntries(entries))
  }, [])

  // Vrais agents et vraies versions de M1 (lus par M4 avec Feign) : ils remplacent les versions de démonstration
  const loadAgentVersions = useCallback(async () => {
    // L'administrateur voit les agents de tous les utilisateurs, en lecture seule (règle de M1)
    const agents = isAdmin ? await listAgents({ all: true }) : await api.apiListM1Agents()
    const lists = await Promise.all(agents.map(async (a) => (await safe(api.apiListAgentVersions(a.id), [])).map((v) => ({
      id: v.id, agentId: a.id, own: !isAdmin || a.ownerId === user.id, agent: a.name, version: `v${v.versionNumber}`, rate: 0, speed: 0, eco: 50, latencyMs: 0, tokens: 0, weak: null,
    }))))
    AGENT_VERSIONS.splice(0, AGENT_VERSIONS.length, ...lists.flat())
    setAgentsTick((n) => n + 1)
    await safe(loadSafety(), null)
  }, [loadSafety, isAdmin, user.id])
  useEffect(() => { safe(loadAgentVersions(), null) }, [loadAgentVersions])
  useEffect(() => { api.apiListSafetyTests().then(setSafetyCases).catch(() => {}) }, [])

  // Chargement initial
  useEffect(() => {
    Promise.all([loadBenchmarks(), loadRuns(), loadRequests(), loadSafety(), api.apiListM1Agents().then(() => setM1DownState(false)).catch(() => setM1DownState(true))])
      .then(() => setOnline(true))
      .catch(() => {
        setOnline(false)
        if (!warned.current) { warned.current = true; toast('Backend M4 injoignable : lancez-le sur le port 8084.') }
      })
  }, [loadBenchmarks, loadRuns, loadRequests, loadSafety, toast])

  // Tant qu'une manche tourne, on interroge M4 toutes les 1,5 s ; quand elle se termine on met à jour classements et sécurité
  const live = runs.some(isLive)
  useEffect(() => {
    if (!live) return undefined
    const t = setInterval(() => safe(loadRuns(), null), 1500)
    return () => clearInterval(t)
  }, [live, loadRuns])
  const doneCount = runs.filter((r) => r.status === 'COMPLETED').length
  useEffect(() => { loadRankings(benchmarks, runs).catch(() => {}) }, [doneCount, benchmarks]) // eslint-disable-line react-hooks/exhaustive-deps

  /* ---------- Manches ---------- */
  const launchRun = async (benchmarkId, versionId) => {
    try {
      const agentId = AGENT_VERSIONS.find((a) => a.id === versionId)?.agentId
      const { runId } = await api.apiStartRun(benchmarkId, versionId, agentId)
      toast(`202 Accepted : manche #${runId} prise en charge par M4.`)
      await loadRuns()
    } catch (e) { fail(e) }
  }
  const retryRun = async (r) => {
    try { await api.apiRetryRun(r.id); toast('Nouvelle manche créée : l’ancienne reste dans l’historique.'); await loadRuns() } catch (e) { fail(e) }
  }
  const deleteRun = async (id) => {
    try { await api.apiDeleteRun(id); toast(`Manche #${id} supprimée.`); await loadRuns() } catch (e) { fail(e) }
  }
  const scoreOf = (r) => r.score ?? 0

  /* ---------- Benchmarks ---------- */
  const addBenchmark = async ({ name, kind, weights }) => {
    try {
      const b = await api.apiCreateBenchmark({ name, kind, weights })
      await loadBenchmarks()
      toast(`Benchmark « ${name} » créé en brouillon.`)
      return b.id
    } catch (e) { fail(e); return null }
  }
  const updateBenchmark = async (id, { name, description, weights }) => {
    try {
      await api.apiUpdateBenchmark(id, { name, description, weights })
      await loadBenchmarks()
      toast(`Benchmark « ${name} » mis à jour.`)
      return true
    } catch (e) { fail(e); return false }
  }
  const addChallenge = async (benchId, c) => {
    try { await api.apiAddChallenge(benchId, c); await loadBenchmarks() } catch (e) { fail(e) }
  }
  const toggleSplit = async (benchId, i) => {
    const c = benchmarks.find((b) => b.id === benchId)?.challenges[i]
    if (!c) return
    try {
      await api.apiUpdateChallenge(benchId, c.id, { split: c.split === 'OPTIMIZATION' ? 'VALIDATION' : 'OPTIMIZATION' })
      await loadBenchmarks()
    } catch (e) { fail(e) }
  }
  const deleteBenchmark = async (id) => {
    try { await api.apiDeleteBenchmark(id); toast('Benchmark supprimé.'); await Promise.all([loadBenchmarks(), loadRuns(), loadRequests()]) } catch (e) { fail(e) }
  }

  /* ---------- Demandes à l'administrateur ---------- */
  const requestAction = async (type, benchmarkId) => {
    try {
      await api.apiCreateRequest(benchmarkId, type)
      await loadRequests()
      toast(type === 'VALIDATE' ? 'Demande de validation envoyée à l’administrateur.' : 'Demande de suppression envoyée à l’administrateur.')
    } catch (e) { fail(e) }
  }
  const decide = async (reqId, accept, reason) => {
    try {
      await api.apiDecide(reqId, accept, reason)
      await Promise.all([loadBenchmarks(), loadRequests(), loadRuns()])
      toast(accept ? 'Demande acceptée.' : 'Demande refusée.')
    } catch (e) { fail(e); await safe(loadRequests(), null) }
  }

  /* ---------- Sécurité ---------- */
  const runSafety = async (versionId) => {
    setSafetyRunning(versionId)
    try {
      const since = Date.now() - 2000
      await api.apiRunSafety(versionId, AGENT_VERSIONS.find((a) => a.id === versionId)?.agentId)
      toast('Tests de sécurité lancés : environ 2 minutes.')
      for (let i = 0; i < 360; i += 1) { // le backend (et Promptfoo) travaillent en arrière-plan : on revient chercher le rapport
        await new Promise((res) => setTimeout(res, 1000))
        const rep = await api.apiSafetyReport(versionId, since)
        if (rep && rep.fresh) { setSafety((s) => ({ ...s, [versionId]: rep })); toast('Tests de sécurité terminés.'); return }
      }
      toast('Les tests de sécurité prennent plus de temps que prévu : rechargez la page dans un instant.')
    } catch (e) { fail(e) } finally { setSafetyRunning(null) }
  }

  // Classement : une ligne par version testée, au format attendu par l'onglet Résultats
  const ranking = (b) => (rankings[b.id] || []).map((x) => {
    const v = AGENT_VERSIONS.find((a) => a.id === x.agentVersionId) || { agent: `Version ${x.agentVersionId}`, version: '' }
    return { id: x.agentVersionId, agent: v.agent, version: v.version, score: x.score, rate: Math.round(x.successRate),
      speed: Math.round(x.speedScore), eco: Math.round(x.economyScore), latencyMs: Math.round(x.avgLatencyMs),
      tokens: Math.round(x.avgTokens), secu: x.safetyScore, manches: x.completedRuns }
  })

  const value = {
    me: user.name, benchmarks, runs, requests, m1Down, attempt: null, safety, ranking, online,
    pendingCount: requests.filter((r) => r.status === 'PENDING').length,
    launchRun, retryRun, deleteRun, scoreOf, addBenchmark, updateBenchmark, addChallenge, toggleSplit, deleteBenchmark, requestAction, decide, runSafety, safetyCases, safetyRunning,
  }
  return <M4Context.Provider value={value}>{children}</M4Context.Provider>
}

export { finalExamCount, requiredExams }
