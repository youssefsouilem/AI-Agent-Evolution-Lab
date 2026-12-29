import { useCallback, useEffect, useRef, useState } from 'react';

// Charge des données et les rafraîchit périodiquement. Garde les anciennes données pendant le rechargement.
export default function usePolling(fn, { interval = 0, deps = [], enabled = true } = {}) {
  const [state, setState] = useState({ data: null, error: null, loading: true });
  const fnRef = useRef(fn);
  fnRef.current = fn;
  const alive = useRef(true);
  useEffect(() => { alive.current = true; return () => { alive.current = false; }; }, []);

  const run = useCallback(async () => {
    try {
      const data = await fnRef.current();

      if (alive.current) setState({ data, error: null, loading: false });
    } catch (error) {
      if (alive.current) setState((s) => ({ data: s.data, error, loading: false }));
    }
  }, []);

  useEffect(() => {
    if (!enabled) return undefined;
    setState((s) => ({ ...s, loading: true }));
    run();
    if (!interval) return undefined;
    const t = setInterval(run, interval);
    return () => clearInterval(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [enabled, interval, run, ...deps]);

  return { ...state, reload: run };
}
