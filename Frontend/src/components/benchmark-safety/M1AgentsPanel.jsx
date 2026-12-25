import { useCallback, useEffect, useState } from 'react'
import * as api from '../../services/benchmarkApi.js'

// Agents de M1 lus par M4 (Feign) : GET /api/benchmarks/agents.
// Chaque agent peut être mis en favori d'un benchmark (M4 ne garde que l'identifiant ; les données restent dans M1).
export default function M1AgentsPanel() {
  const [agents, setAgents] = useState([])
  const [benchmarks, setBenchmarks] = useState([])
  const [benchmarkId, setBenchmarkId] = useState('')
  const [favorites, setFavorites] = useState([])
  const [message, setMessage] = useState('')

  const loadFavorites = useCallback((id) => {
    if (!id) { setFavorites([]); return }
    api.apiListFavoriteAgents(id).then(setFavorites).catch(() => setFavorites([]))
  }, [])

  useEffect(() => {
    api.apiListM1Agents().then(setAgents).catch(() => setMessage('Agents de M1 indisponibles (M1 ou M4 arrêté ?).'))
    api.listBenchmarks().then((list) => { setBenchmarks(list); if (list[0]) setBenchmarkId(String(list[0].id)) }).catch(() => {})
  }, [])

  useEffect(() => { loadFavorites(benchmarkId) }, [benchmarkId, loadFavorites])

  const addFavorite = (agentId) => {
    api.apiAddFavoriteAgent(benchmarkId, agentId)
      .then(() => { setMessage('Agent enregistré en favori.'); loadFavorites(benchmarkId) })
      .catch((e) => setMessage(api.apiMessage(e)))
  }

  const box = { border: '1px solid #ccc', borderRadius: 8, padding: 12, margin: '12px 0' }
  return (
    <section style={box} aria-label="Agents de M1">
      <b>Agents de M1 (lus par M4)</b>
      {message && <div role="status" style={{ margin: '6px 0' }}>{message}</div>}
      {agents.length === 0 && !message && <div>Aucun agent dans M1.</div>}
      <div style={{ margin: '6px 0' }}>
        Benchmark favori :{' '}
        <select value={benchmarkId} onChange={(e) => setBenchmarkId(e.target.value)}>
          {benchmarks.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
        </select>
      </div>
      <ul style={{ margin: 0, paddingLeft: 18 }}>
        {agents.map((a) => (
          <li key={a.id} style={{ margin: '4px 0' }}>
            #{a.id} {a.name} {a.status ? `(${a.status})` : ''}{' '}
            <button className="bt sm" disabled={!benchmarkId} onClick={() => addFavorite(a.id)}>Mettre en favori</button>
          </li>
        ))}
      </ul>
      {favorites.length > 0 && (
        <div style={{ marginTop: 8 }}>
          <b>Favoris de ce benchmark :</b> {favorites.map((f) => f.name).join(', ')}
        </div>
      )}
    </section>
  )
}
