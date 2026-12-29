import { useCallback, useEffect, useState } from 'react'
import { anomalyEngineApi } from '../services/monitoringApi'
import { readHealth } from '../components/anomaly-monitoring/engineUtils'

// status: 'checking' | 'up' (Python engine answers) | 'down' (M6 is up, engine is not) | 'unreachable' (M6 itself is not)
// Also exposes `health` (raw answer), `modelLoaded` (true / false / undefined when unknown) and `checkedAt`.
export function useEngineStatus() {
  const [state, setState] = useState({ status: 'checking', health: null, modelLoaded: undefined, checkedAt: null })
  const refresh = useCallback(async () => {
    setState((old) => ({ ...old, status: 'checking' }))
    try {
      const health = await anomalyEngineApi.health()
      const { up, modelLoaded } = readHealth(health)
      setState({ status: up ? 'up' : 'down', health, modelLoaded, checkedAt: new Date() })
    } catch {
      setState({ status: 'unreachable', health: null, modelLoaded: undefined, checkedAt: new Date() })
    }
  }, [])
  useEffect(() => { refresh() }, [refresh])
  return { ...state, refresh }
}
