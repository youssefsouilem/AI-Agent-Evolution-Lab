import { useMemo, useState } from 'react';
import { Download, List, GitBranch, Pencil, Search, Trash2 } from 'lucide-react';
import { analyticsRequest } from '../../services/analyticsApi';
import { date, Empty, ErrorNotice, exportJSON, Modal, SOURCES } from './shared';

export function HistoryView({ events, isAdmin, refresh }) {
  const [search, setSearch] = useState('');
  const [source, setSource] = useState('');
  const [type, setType] = useState('');
  const [from, setFrom] = useState('');
  const [until, setUntil] = useState('');
  const [view, setView] = useState('table');
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState(null);
  const [edit, setEdit] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [trace, setTrace] = useState('');
  const correlation = event => event.correlationId || event.executionId || '';
  const filtered = useMemo(() => events.filter(e => (!source || e.source === source) && (!type || e.type === type)
    && (!from || e.occurredAt?.slice(0, 10) >= from) && (!until || e.occurredAt?.slice(0, 10) <= until)
    && `${e.id} ${e.type} ${e.source} ${e.agentName || ''} ${correlation(e)}`.toLowerCase().includes(search.toLowerCase()))
    .sort((a, b) => Date.parse(b.occurredAt) - Date.parse(a.occurredAt)), [events, source, type, from, until, search]);
  const traces = [...new Set(filtered.map(correlation).filter(Boolean))];
  const chain = filtered.filter(e => !trace || String(correlation(e)) === trace).toSorted((a, b) => Date.parse(a.occurredAt) - Date.parse(b.occurredAt));
  const pageCount = Math.max(1, Math.ceil(filtered.length / 15));
  const current = Math.min(page, pageCount - 1);
  async function saveNote(event) {
    event.preventDefault(); setBusy(true); setError('');
    try { await analyticsRequest(`/api/audit/${encodeURIComponent(edit.id)}/annotation`, { method: 'PATCH', body: { annotation: edit.annotation.trim() } }); setEdit(null); refresh(); }
    catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  async function remove() {
    if (!window.confirm(`Supprimer ${filtered.length} événements affichés ? Cette action dépend des droits et de la politique de conservation appliqués par M7.`)) return;
    setBusy(true); setError('');
    try { await analyticsRequest('/api/history', { method: 'DELETE', body: { eventIds: filtered.map(e => e.id), scope: 'platform' } }); refresh(); }
    catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <section className="m7-panel">
    <div className="m7-section-head"><div><h2>{isAdmin ? 'Traçabilité des événements' : 'Mes événements'}</h2><p>{filtered.length} événement(s) chargés · tous les services</p></div><div className="m7-actions"><button onClick={() => exportJSON('historique-m7.json', filtered)} disabled={!filtered.length}><Download size={16} /> Exporter</button>{isAdmin && <button className="m7-delete" onClick={remove} disabled={busy || !filtered.length}><Trash2 size={16} /> Supprimer la sélection</button>}</div></div>
    <ErrorNotice message={error} />
    <div className="m7-filters"><label><Search size={16} /><input aria-label="Rechercher dans l’historique" placeholder="Événement, agent, corrélation…" value={search} onChange={e => { setSearch(e.target.value); setPage(0); }} /></label><select aria-label="Service" value={source} onChange={e => { setSource(e.target.value); setPage(0); }}><option value="">Tous les services</option>{SOURCES.map(s => <option key={s.id} value={s.id}>{s.id} · {s.label}</option>)}</select><select aria-label="Type d’événement" value={type} onChange={e => { setType(e.target.value); setPage(0); }}><option value="">Tous les types</option>{[...new Set(events.map(e => e.type))].map(t => <option key={t}>{t}</option>)}</select><label>Du <input type="date" value={from} onChange={e => setFrom(e.target.value)} /></label><label>Au <input type="date" min={from} value={until} onChange={e => setUntil(e.target.value)} /></label><button onClick={() => { setSearch(''); setSource(''); setType(''); setFrom(''); setUntil(''); setPage(0); }}>Réinitialiser</button></div>
    <div className="m7-section-head"><div className="m7-segment"><button aria-pressed={view === 'table'} onClick={() => setView('table')}><List size={16} /> Tableau</button><button aria-pressed={view === 'timeline'} onClick={() => setView('timeline')}><GitBranch size={16} /> Parcours des événements</button></div>{view === 'timeline' && <select aria-label="Corrélation" value={trace} onChange={e => setTrace(e.target.value)}><option value="">Toutes les corrélations</option>{traces.map(id => <option key={id} value={id}>{id}</option>)}</select>}</div>
    {view === 'table' ? <>{filtered.length ? <div className="m7-table-wrap"><table><thead><tr><th>Événement</th><th>Service</th><th>Corrélation</th><th>Résultat</th><th>Date</th><th>Actions</th></tr></thead><tbody>{filtered.slice(current * 15, current * 15 + 15).map(e => <tr key={e.id}><td><strong>{e.type}</strong><small>{e.id}</small></td><td><span className="m7-chip">{e.source}</span></td><td>{correlation(e) || 'Non renseignée'}</td><td>{e.score != null ? `${e.score} / 100` : e.verdict || e.status || 'Enregistré'}</td><td>{date(e.occurredAt)}</td><td><div className="m7-actions"><button onClick={() => setSelected(e)}>Détails</button>{isAdmin && <button aria-label={`Annoter ${e.id}`} onClick={() => setEdit({ id: e.id, annotation: e.annotation || '' })}><Pencil size={15} /></button>}</div></td></tr>)}</tbody></table></div> : <Empty text="Aucun événement à afficher pour ces filtres." />}<div className="m7-pagination"><button disabled={!current} onClick={() => setPage(current - 1)}>Précédent</button><span>Page {current + 1} / {pageCount}</span><button disabled={current + 1 >= pageCount} onClick={() => setPage(current + 1)}>Suivant</button></div></> : <><p className="m7-caption">Chronologie issue des événements reçus. Choisissez une corrélation pour suivre un parcours précis. Sans corrélation, l’ordre des dates ne prouve pas une dépendance.</p>{chain.length ? <ol className="m7-timeline">{chain.map(e => <li key={e.id}><span className="m7-chip">{e.source}</span><div><strong>{e.type}</strong><p>{date(e.occurredAt)} · {e.id}</p><small>{correlation(e) || 'Événement non corrélé'}</small></div><button onClick={() => setSelected(e)}>Ouvrir</button></li>)}</ol> : <Empty />}</>}
    {selected && <Modal title="Preuve d’événement" close={() => setSelected(null)}><dl>{Object.entries(selected).map(([key, value]) => <div key={key}><dt>{key}</dt><dd>{typeof value === 'object' ? JSON.stringify(value) : String(value)}</dd></div>)}</dl><button onClick={() => exportJSON(`evenement-${selected.id}.json`, selected)}>Exporter cet événement</button></Modal>}
    {edit && <Modal title="Ajouter / modifier l’annotation" close={() => !busy && setEdit(null)}><form onSubmit={saveNote}><p>La note complète la trace sans modifier l’événement d’origine.</p><label>Annotation<textarea required maxLength={2000} value={edit.annotation} onChange={e => setEdit({ ...edit, annotation: e.target.value })} /></label><ErrorNotice message={error} /><button className="m7-primary" disabled={busy || !edit.annotation.trim()}>{busy ? 'Enregistrement…' : 'Enregistrer'}</button></form></Modal>}
  </section>;
}
