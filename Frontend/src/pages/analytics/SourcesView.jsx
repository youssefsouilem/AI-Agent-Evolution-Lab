import { useEffect, useState } from 'react';
import { Pencil, Plus, RefreshCw, Trash2 } from 'lucide-react';
import { analyticsRequest } from '../../services/analyticsApi';
import { date, Empty, ErrorNotice, Modal, SOURCES } from './shared';

export function SourcesView() {
  const [items, setItems] = useState([]);
  const [error, setError] = useState('');
  const [revision, setRevision] = useState(0);
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [edit, setEdit] = useState(null);
  useEffect(() => {
    const controller = new AbortController(); setLoading(true); setError('');
    analyticsRequest('/api/sources', { signal: controller.signal }).then(data => {
      const list = Array.isArray(data) ? data : data.items;
      if (!Array.isArray(list)) throw new Error('Liste des sources invalide.');
      if (!controller.signal.aborted) setItems(list);
    }).catch(e => { if (!controller.signal.aborted) setError(e.message); }).finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [revision]);
  async function save(e) {
    e.preventDefault(); setBusy(true); setError('');
    try { await analyticsRequest(`/api/sources${edit.id ? `/${encodeURIComponent(edit.id)}` : ''}`, { method: edit.id ? 'PUT' : 'POST', body: { service: edit.service, endpoint: edit.endpoint.trim(), eventTypes: edit.eventTypes.split(',').map(s => s.trim()).filter(Boolean), enabled: edit.enabled } }); setEdit(null); setRevision(v => v + 1); }
    catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  async function remove(item) {
    if (!window.confirm(`Retirer la source ${item.service} ? Les événements déjà enregistrés seront conservés.`)) return;
    setBusy(true); setError('');
    try { await analyticsRequest(`/api/sources/${encodeURIComponent(item.id)}`, { method: 'DELETE' }); setRevision(v => v + 1); }
    catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <section className="m7-panel"><div className="m7-section-head"><div><h2>Configuration des sources</h2><p>Les événements sont envoyés par les autres services vers l’API REST M7.</p></div><div className="m7-actions"><button onClick={() => setRevision(v => v + 1)} disabled={loading}><RefreshCw size={16} /> Vérifier</button><button className="m7-primary" onClick={() => setEdit({ service: 'M1', endpoint: '/api/events', eventTypes: '', enabled: true })}><Plus size={16} /> Ajouter une source</button></div></div><ErrorNotice message={error} />
    {loading ? <p role="status">Chargement des sources…</p> : !items.length ? <Empty text="Aucune source configurée reçue. Ajoutez une source lorsque l’API M7 sera disponible." /> : <div className="m7-table-wrap"><table><thead><tr><th>Service</th><th>Adresse de réception</th><th>Collecte</th><th>Dernier événement</th><th>Actions</th></tr></thead><tbody>{items.map(item => <tr key={item.id}><td>{item.service}</td><td>{item.endpoint}</td><td>{item.enabled ? 'Activée' : 'Désactivée'}</td><td>{date(item.lastReceivedAt)}</td><td><div className="m7-actions"><button onClick={() => setEdit({ ...item, eventTypes: (item.eventTypes || []).join(', ') })}><Pencil size={15} /> Modifier</button><button className="m7-delete" disabled={busy} onClick={() => remove(item)}><Trash2 size={15} /> Retirer</button></div></td></tr>)}</tbody></table></div>}
    {edit && <Modal title={edit.id ? 'Modifier la source' : 'Ajouter une source'} close={() => !busy && setEdit(null)}><form onSubmit={save}><label>Microservice<select value={edit.service} onChange={e => setEdit({ ...edit, service: e.target.value })}>{SOURCES.map(s => <option key={s.id} value={s.id}>{s.id} · {s.label}</option>)}</select></label><label>Adresse de réception<input required maxLength={200} placeholder="/api/events" value={edit.endpoint} readOnly /></label><label>Types d’événements acceptés<input required placeholder="TYPE_A, TYPE_B" value={edit.eventTypes} onChange={e => setEdit({ ...edit, eventTypes: e.target.value })} /></label><label className="m7-check"><input type="checkbox" checked={edit.enabled} onChange={e => setEdit({ ...edit, enabled: e.target.checked })} /> Activer la collecte</label><p className="m7-caption">Cette source contrôle les événements acceptés par M7. Si la collecte REST est activée côté serveur, elle autorise aussi la lecture périodique du service correspondant.</p><ErrorNotice message={error} /><button className="m7-primary" disabled={busy || !edit.endpoint.trim() || !edit.eventTypes.trim()}>{busy ? 'Enregistrement…' : 'Enregistrer la source'}</button></form></Modal>}
  </section>;
}
