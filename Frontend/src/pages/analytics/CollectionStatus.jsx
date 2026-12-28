import { useEffect, useState } from 'react';
import { analyticsRequest } from '../../services/analyticsApi';
import { ErrorNotice } from './shared';

export function CollectionStatus({ refresh }) {
  const [state, setState] = useState({services: {}});
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => {
    const controller = new AbortController();
    analyticsRequest('/api/collection/status', {signal: controller.signal}).then(setState)
      .catch(e => {if (!controller.signal.aborted) setError(e.message);});
    return () => controller.abort();
  }, []);
  async function sync() {
    setBusy(true); setError('');
    try {setState(await analyticsRequest('/api/collection/sync', {method: 'POST'})); refresh();}
    catch(e) {setError(e.message);} finally {setBusy(false);}
  }
  return <section className="m7-panel"><div className="m7-section-head"><div><h2>Collecte des données réelles</h2><p>Lecture des API autorisées. Les instantanés sont identifiés comme tels ; aucun résultat n’est simulé.</p></div><button className="m7-primary" disabled={busy || state.running} onClick={sync}>{busy ? 'Collecte en cours…' : 'Synchroniser les services'}</button></div>
    <ErrorNotice message={error} />
    <div className="m7-service-grid">{Object.entries(state.services || {}).map(([name, result]) => <article key={name}><span className="m7-chip">{name}</span><strong>{result.status}</strong><small>{result.observed ?? 0} éléments observés · {result.imported ?? 0} nouveaux instantanés</small></article>)}</div>
    <p>UNAVAILABLE : service arrêté ou inaccessible. HTTP_401/403 : authentification ou droits refusés. Un service absent n’est pas remplacé par des données fictives.</p>
  </section>;
}
