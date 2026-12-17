import { useCallback, useEffect, useState } from 'react';
import { anomalyEngineApi } from '../services/monitoringApi';

export function useEngineStatus() {
  const [status, setStatus] = useState('checking');
  const refresh = useCallback(async () => {
    try {
      const health = await anomalyEngineApi.health();
      setStatus(['UP', 'OK', 'HEALTHY'].includes(String(health.status).toUpperCase()) && health.modelLoaded === true ? 'up' : 'down');
    } catch (error) { setStatus((error.status ?? error.response?.status) === 503 ? 'down' : 'unreachable'); }
  }, []);
  useEffect(() => { refresh(); }, [refresh]);
  return { status, refresh };
}
